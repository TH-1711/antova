package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.common.ai.AiClient.AnswerResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.FoundWarning;
import vn.antova.common.ai.AiClient.RiskResult;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.persistence.AiMode;

/** Phần giải thích AI kèm theo câu trả lời và cảnh báo được lưu và trả lại nguyên vẹn. */
@ExtendWith(OutputCaptureExtension.class)
class ExplanationTest extends ApiTestSupport {

    private static final String SHARED_CASE = "00000000-0000-4000-8000-000000000101";
    private static final String EXPLANATION =
            "{\"read\":[{\"page\":47,\"clause\":\"Mục 5\"}],\"flags\":[\"Cần người kiểm tra\"],\"n\":1.5}";

    @Test
    void cauTraLoiGiuNguyenPhanGiaiThich() throws Exception {
        var token = register(newEmail());
        var questions = saveBid(token) + "/questions";
        stubAnswer(json(EXPLANATION));

        var question = ask(questions, token);

        assertThat(waitForStatus(question, token)).isEqualTo("DONE");
        assertThat(body(question, token)).contains("\"explanation\":" + EXPLANATION);
        assertThat(JsonPath.<Object>read(body(questions, token), "$.data[0].explanation")).isNull();
        assertThat(body(questions, token)).contains("\"explanation\":null");
        verify(aiClient).answer(
                eq(companyOf(token)), eq(TENDER_ID), eq("Cần gì?"), any(), anyList(), anyList());
    }

    @Test
    void khongCoThiGiaiThichTrong(CapturedOutput output) throws Exception {
        var token = register(newEmail());
        var questions = saveBid(token) + "/questions";
        stubAnswer(null);

        var question = ask(questions, token);

        assertThat(waitForStatus(question, token)).isEqualTo("DONE");
        assertThat(body(question, token)).contains("\"explanation\":null");
        assertThat(output).doesNotContain("Bỏ phần giải thích");
    }

    @Test
    void quaDaiHoacKhongPhaiObjectThiBoVaGhiLog(CapturedOutput output) throws Exception {
        var token = register(newEmail());
        var questions = saveBid(token) + "/questions";
        var tooLong = "{\"text\":\"" + "a".repeat(40_000) + "\"}";

        for (var explanation : new String[] {tooLong, "[\"bi-mat\"]"}) {
            stubAnswer(json(explanation));
            var question = ask(questions, token);

            assertThat(waitForStatus(question, token)).isEqualTo("DONE");
            assertThat(body(question, token)).contains("\"explanation\":null");
            var id = question.substring(question.lastIndexOf('/') + 1);
            assertThat(output).containsOnlyOnce(
                    "Bỏ phần giải thích của " + id + ", độ dài " + explanation.length());
        }
        assertThat(output).doesNotContain("bi-mat").doesNotContain("aaaaaaaaaa");
    }

    @Test
    void canhBaoGiuNguyenPhanGiaiThich() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        extractRequirements(token);
        when(aiClient.scanRisks(any(), anyList(), anyList())).thenReturn(new RiskResult(
                AiMode.MOCK, List.of(warning("HIGH", json(EXPLANATION)), warning("LOW", null))));

        var scan = start(bid + "/risk-scans", "", token);

        assertThat(waitForStatus(scan, token)).isEqualTo("DONE");
        var body = body(scan, token);
        assertThat(body).contains("\"explanation\":" + EXPLANATION);
        assertThat(JsonPath.<Object>read(body, "$.data.warnings[1].explanation")).isNull();
        var list = body(bid + "/risk-scans", token);
        assertThat(JsonPath.<Object>read(list, "$.data[0].warnings[0].explanation")).isNull();
        assertThat(list).doesNotContain("Cần người kiểm tra");
    }

    private void stubAnswer(JsonNode explanation) {
        when(aiClient.answer(any(), any(), anyString(), any(), anyList(), anyList())).thenReturn(new AnswerResult(
                AiMode.MOCK, true, "Có", List.of(new Source(51, "Có quy mô")), null, explanation));
    }

    private void extractRequirements(String token) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Hợp đồng", ">= 900 triệu", 51, "Có quy mô tối thiểu", "Gây loại"))));
        assertThat(waitForStatus(start(TENDER + "/extractions", "", token), token)).isEqualTo("DONE");
    }

    private String saveBid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }

    private String ask(String questions, String token) throws Exception {
        return start(questions, "{\"text\":\"Cần gì?\"}", token);
    }

    private String start(String url, String body, String token) throws Exception {
        return mvc.perform(json(url, body).header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
    }

    private String body(String url, String token) throws Exception {
        return mvc.perform(get(url).header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static FoundWarning warning(String severity, JsonNode explanation) {
        return new FoundWarning(
                "Thiếu", "Chi tiết", severity, SHARED_CASE, 51, "Có quy mô tối thiểu", explanation);
    }

    private static JsonNode json(String text) {
        return JsonMapper.builder().build().readTree(text);
    }

    static UUID companyOf(String token) {
        var payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        return UUID.fromString(JsonPath.read(payload, "$.companyId"));
    }
}
