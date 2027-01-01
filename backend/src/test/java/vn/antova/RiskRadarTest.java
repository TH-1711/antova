package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.FoundWarning;
import vn.antova.common.ai.AiClient.RiskResult;
import vn.antova.common.persistence.AiMode;

/** Những gì màn Radar Rủi Ro dựa vào: thẻ cảnh báo lấy từ lần quét xong mới nhất, và không lộ sang công ty khác. */
class RiskRadarTest extends ApiTestSupport {

    private static final String SHARED_CASE = "00000000-0000-4000-8000-000000000101";

    @Test
    void congTyKhacKhongThayLanQuet() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var bid = scannableBid(owner);
        stubScan(warning(SHARED_CASE, null));
        var scan = start(bid + "/risk-scans", owner);
        assertThat(waitForStatus(scan, owner)).isEqualTo("DONE");

        mvc.perform(get(scan).header("Authorization", stranger))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"))
                .andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(post(bid + "/risk-scans").header("Authorization", stranger))
                .andExpect(status().isNotFound());
        // Danh sách lọc theo công ty: trả rỗng, giống hệt gói không tồn tại, nên không lộ gói có thật.
        var unknownBid = "/api/v1/bids/" + UUID.randomUUID();
        for (var url : new String[] {bid, unknownBid}) {
            mvc.perform(get(url + "/risk-scans").header("Authorization", stranger))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(0));
        }
    }

    @Test
    void lanQuetLoiKhongCheMatLanDaXong() throws Exception {
        var token = register(newEmail());
        var bid = scannableBid(token);
        when(aiClient.scanRisks(any(), anyList(), anyList())).thenReturn(
                new RiskResult(AiMode.MOCK, List.of(warning(SHARED_CASE, null))),
                new RiskResult(AiMode.MOCK, List.of(warning(UUID.randomUUID().toString(), null))));
        var done = start(bid + "/risk-scans", token);
        assertThat(waitForStatus(done, token)).isEqualTo("DONE");
        var failed = start(bid + "/risk-scans", token);
        assertThat(waitForStatus(failed, token)).isEqualTo("FAILED");

        mvc.perform(get(bid + "/risk-scans").header("Authorization", token))
                .andExpect(jsonPath("$.data[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data[1].status").value("DONE"))
                .andExpect(jsonPath("$.data[1].id").value(done.substring(done.lastIndexOf('/') + 1)));
    }

    @Test
    void xoaCaTruotThiTheCanhBaoVanConCaGoc() throws Exception {
        var token = register(newEmail());
        var bid = scannableBid(token);
        var body = "{\"title\":\"Ca riêng\",\"category\":\"Phần mềm\",\"reason\":\"Thiếu\",\"lesson\":\"Đủ\"}";
        var created = mvc.perform(json("/api/v1/loss-cases", body).header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String caseId = JsonPath.read(created, "$.data.id");
        // requirement null: AI không chắc câu trích thuộc yêu cầu nào, thẻ không được nói là đã kiểm.
        var explanation = "{\"lossCase\":{\"id\":\"" + caseId + "\",\"title\":\"Ca riêng\","
                + "\"category\":\"Phần mềm\",\"reason\":\"Thiếu\",\"lesson\":\"Đủ\"},"
                + "\"requirement\":null,\"sameCategory\":false,\"checks\":[\"LOSS_CASE_EXISTS\"]}";
        stubScan(warning(caseId, explanation));
        var scan = start(bid + "/risk-scans", token);
        assertThat(waitForStatus(scan, token)).isEqualTo("DONE");

        mvc.perform(delete("/api/v1/loss-cases/" + caseId).header("Authorization", token))
                .andExpect(status().isNoContent());

        var result = mvc.perform(get(scan).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.warnings[0].lossCaseTitle").value("Ca riêng"))
                .andExpect(jsonPath("$.data.warnings[0].page").value(51))
                .andExpect(jsonPath("$.data.warnings[0].quote").value("Có quy mô tối thiểu"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(result).contains("\"explanation\":" + explanation);
    }

    private void stubScan(FoundWarning warning) {
        when(aiClient.scanRisks(any(), anyList(), anyList()))
                .thenReturn(new RiskResult(AiMode.MOCK, List.of(warning)));
    }

    private static FoundWarning warning(String lossCaseId, String explanation) {
        var json = explanation == null ? null : JsonMapper.builder().build().readTree(explanation);
        return new FoundWarning("Thiếu", "Chi tiết", "HIGH", lossCaseId, 51, "Có quy mô tối thiểu", json);
    }

    /** Gói đang dự thầu đã trích yêu cầu, đủ điều kiện để quét. */
    private String scannableBid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Hợp đồng", ">= 900 triệu", 51, "Có quy mô tối thiểu", "Gây loại"))));
        assertThat(waitForStatus(start(TENDER + "/extractions", token), token)).isEqualTo("DONE");
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }

    private String start(String url, String token) throws Exception {
        return mvc.perform(post(url).header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
    }
}
