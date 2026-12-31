package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import vn.antova.aihub.dto.PageData;
import vn.antova.common.ai.AiClient.AnswerResult;
import vn.antova.common.ai.AiClient.DraftResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.FoundWarning;
import vn.antova.common.ai.AiClient.RiskResult;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;

/** Từ năng lực công ty, gói dự thầu tới soạn hồ sơ, hỏi đáp và quét rủi ro. */
class BidFlowTest extends ApiTestSupport {

    private static final String SHARED_CASE = "00000000-0000-4000-8000-000000000101";
    private static final Source SOURCE = new Source(51, "Có quy mô tối thiểu");

    @Test
    void nangLucChiCongTyMinhSuaXoaDuoc() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var body = "{\"name\":\"Hợp đồng A\",\"amount\":950000000,\"expiresOn\":\"2027-01-31\"}";
        var created = mvc.perform(json("/api/v1/capabilities?kind=CONTRACT", body).header("Authorization", owner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.detail").value(""))
                .andReturn().getResponse().getContentAsString();
        var url = "/api/v1/capabilities/" + JsonPath.read(created, "$.data.id");

        mvc.perform(json(put(url), body).header("Authorization", stranger)).andExpect(status().isNotFound());
        mvc.perform(delete(url).header("Authorization", stranger)).andExpect(status().isNotFound());
        mvc.perform(json(put(url), "{\"name\":\"Hợp đồng B\"}").header("Authorization", owner))
                .andExpect(jsonPath("$.data.name").value("Hợp đồng B"))
                .andExpect(jsonPath("$.data.amount").isEmpty());
        mvc.perform(delete(url).header("Authorization", owner)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/capabilities?kind=CONTRACT").header("Authorization", owner))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void nangLucNhapSaiThiBaoLoi() throws Exception {
        var token = register(newEmail());
        mvc.perform(json("/api/v1/capabilities?kind=CONTRACT", "{\"name\":\" \",\"amount\":-1}")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.length()").value(2));
        mvc.perform(json("/api/v1/capabilities?kind=KHAC", "{\"name\":\"a\"}").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("unknown_kind"));
    }

    @Test
    void goiDuThauDiDungTrangThai() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var bid = saveBid(owner);

        mvc.perform(post(TENDER + "/bids").header("Authorization", owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("bid_exists"));
        mvc.perform(json(patch(bid), "{\"status\":\"WON\"}").header("Authorization", owner))
                .andExpect(status().isConflict());
        mvc.perform(json(patch(bid), "{\"status\":\"PREPARING\"}").header("Authorization", owner))
                .andExpect(jsonPath("$.data.nextStatuses[0]").value("SUBMITTED"));
        mvc.perform(get("/api/v1/bids?status=PREPARING").header("Authorization", owner))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].tender.code").value("IB2500123456"));
        mvc.perform(get(TENDER + "/bids").header("Authorization", stranger))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get(bid).header("Authorization", stranger)).andExpect(status().isNotFound());
        mvc.perform(post(bid + "/drafts").header("Authorization", stranger)
                        .contentType("application/json").content("{\"kind\":\"TECHNICAL\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void hsmtDuocTachTrangRoiGuiChoAi() throws Exception {
        var token = register(newEmail());
        mvc.perform(get(TENDER + "/document").header("Authorization", token))
                .andExpect(jsonPath("$.data.pageCount").value(0));
        mvc.perform(json(put(TENDER + "/document"), "{\"content\":\"Trang một\\f \\fTrang ba\"}")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageCount").value(2));
        extractRequirements(token);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<?>> pages = ArgumentCaptor.forClass(List.class);
        Mockito.verify(aiClient).extractRequirements(anyString(), pages.capture(), anyBoolean());
        assertThat(pages.getValue()).isEqualTo(List.of(new PageData(1, "Trang một"), new PageData(3, "Trang ba")));
    }

    @Test
    void soanBanNhapRoiDuyet() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var request = "{\"kind\":\"TECHNICAL\"}";
        mvc.perform(json(bid + "/drafts", request).header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("no_requirements"));

        extractRequirements(token);
        when(aiClient.writeDraft(anyString(), any(), anyBoolean()))
                .thenReturn(new DraftResult(AiMode.API, "Nội dung", List.of(SOURCE)));
        var draft = start(bid + "/drafts", request, token);
        assertThat(waitForStatus(draft, token)).isEqualTo("DONE");
        mvc.perform(json(patch(draft), "{\"approved\":true}").header("Authorization", token))
                .andExpect(jsonPath("$.data.review").value("APPROVED"))
                .andExpect(jsonPath("$.data.aiMode").value("API"))
                .andExpect(jsonPath("$.data.citations[0].page").value(51));
        mvc.perform(json(patch(draft), "{\"approved\":true}").header("Authorization", register(newEmail())))
                .andExpect(status().isNotFound());

        mvc.perform(delete(bid).header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(get(draft).header("Authorization", token)).andExpect(status().isNotFound());
    }

    @Test
    void aiLoiThiNguoiDungThayLyDo() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        when(aiClient.answer(anyString(), any(), anyList(), anyBoolean())).thenThrow(new AiException("Khóa API không hợp lệ.", null));
        var question = start(bid + "/questions", "{\"text\":\"Cần gì?\"}", token);
        assertThat(waitForStatus(question, token)).isEqualTo("FAILED");
        mvc.perform(get(question).header("Authorization", token))
                .andExpect(jsonPath("$.data.failureReason").value("Khóa API không hợp lệ."));
    }

    @Test
    void cauTraLoiPhaiCoCanCuTruKhiKhongTimThay() throws Exception {
        var token = register(newEmail());
        var questions = saveBid(token) + "/questions";
        var body = "{\"text\":\"Cần gì?\"}";
        when(aiClient.answer(anyString(), any(), anyList(), anyBoolean())).thenReturn(
                new AnswerResult(AiMode.MOCK, true, "Có", List.of()),
                new AnswerResult(AiMode.MOCK, false, "Không thấy", List.of()),
                new AnswerResult(AiMode.MOCK, true, "Có", List.of(SOURCE)));
        assertThat(waitForStatus(start(questions, body, token), token)).isEqualTo("FAILED");
        assertThat(waitForStatus(start(questions, body, token), token)).isEqualTo("DONE");
        assertThat(waitForStatus(start(questions, body, token), token)).isEqualTo("DONE");
    }

    @Test
    void quetRuiRoDanToiCaTruot() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        extractRequirements(token);
        when(aiClient.scanRisks(any(), anyList(), anyList(), anyBoolean())).thenReturn(
                new RiskResult(AiMode.MOCK, List.of(warning("LOW", SHARED_CASE), warning("HIGH", SHARED_CASE))),
                new RiskResult(AiMode.MOCK, List.of(warning("LOW", java.util.UUID.randomUUID().toString()))));

        var scan = start(bid + "/risk-scans", "", token);
        assertThat(waitForStatus(scan, token)).isEqualTo("DONE");
        mvc.perform(get(scan).header("Authorization", token))
                .andExpect(jsonPath("$.data.warnings[0].severity").value("HIGH"))
                .andExpect(jsonPath("$.data.warnings[0].lossCaseTitle").isNotEmpty());
        assertThat(waitForStatus(start(bid + "/risk-scans", "", token), token)).isEqualTo("FAILED");
        mvc.perform(get(scan).header("Authorization", register(newEmail()))).andExpect(status().isNotFound());
    }

    @Test
    void caTruotRiengChiCongTyMinhThay() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var body = "{\"title\":\"Ca A\",\"category\":\"Phần mềm\",\"reason\":\"Thiếu\",\"lesson\":\"Đủ\"}";
        var created = mvc.perform(json("/api/v1/loss-cases", body).header("Authorization", owner))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var url = "/api/v1/loss-cases/" + JsonPath.read(created, "$.data.id");
        mvc.perform(get("/api/v1/loss-cases").header("Authorization", owner))
                .andExpect(jsonPath("$.meta.total").value(4));
        mvc.perform(get("/api/v1/loss-cases").header("Authorization", stranger))
                .andExpect(jsonPath("$.meta.total").value(3));
        mvc.perform(delete(url).header("Authorization", stranger)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/loss-cases/" + SHARED_CASE).header("Authorization", owner))
                .andExpect(status().isNotFound());
        mvc.perform(delete(url).header("Authorization", owner)).andExpect(status().isNoContent());
    }

    private static FoundWarning warning(String severity, String lossCaseId) {
        return new FoundWarning("Thiếu", "Chi tiết", severity, lossCaseId, 51, "Có quy mô tối thiểu");
    }

    private String saveBid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }

    private void extractRequirements(String token) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList(), anyBoolean())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Hợp đồng", ">= 900 triệu", 51, "Có quy mô tối thiểu", "Gây loại"))));
        assertThat(waitForStatus(start(TENDER + "/extractions", "", token), token)).isEqualTo("DONE");
    }

    private String start(String url, String body, String token) throws Exception {
        return mvc.perform(json(url, body).header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
    }
}
