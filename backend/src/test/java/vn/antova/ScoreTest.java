package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.aihub.dto.ScoreInput;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;

/** POST /api/v1/score: đầu vào lấy từ database theo công ty của token, kết quả giữ tên trường SCORE. */
class ScoreTest extends RequirementTestSupport {

    private static final String SCORE = "/api/v1/score";

    @Test
    void chiGuiYeuCauDaXacNhanKemNguong() throws Exception {
        var token = register(newEmail());
        var id = confirmedRequirement(token);
        when(aiClient.score(anyString(), anyList(), anyList())).thenReturn(new ScoreResult(
                TENDER_ID.toString(),
                List.of(new ScoreRow(id, "chua_ro", "can_doc_lai", "Chưa có chỉ số", 1, List.of())),
                "can_bo_sung"));

        score(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dossier_id").value(TENDER_ID.toString()))
                .andExpect(jsonPath("$.data.results[0].requirement_id").value(id))
                .andExpect(jsonPath("$.data.results[0].missing_docs").isArray())
                .andExpect(jsonPath("$.data.conclusion").value("can_bo_sung"));

        var sent = sentRequirements();
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst().metric()).isEqualTo("similar_contract_value");
        assertThat(sent.getFirst().value()).isEqualByComparingTo("900000000");
    }

    @Test
    void suaDieuKienThiKhongDungNguongCu() throws Exception {
        var token = register(newEmail());
        var id = confirmedRequirement(token);
        review(id, "{\"condition\":\">= 2.000.000.000 VND\",\"confirmed\":true}", token);
        when(aiClient.score(anyString(), anyList(), anyList())).thenReturn(empty());

        score(token).andExpect(status().isOk());

        assertThat(sentRequirements().getFirst().value()).isNull();
    }

    @Test
    void congTyKhacKhongThayYeuCauCuaMinh() throws Exception {
        confirmedRequirement(register(newEmail()));
        when(aiClient.score(anyString(), anyList(), anyList())).thenReturn(empty());

        score(register(newEmail())).andExpect(status().isOk());

        assertThat(sentRequirements()).isEmpty();
    }

    @Test
    void aiLoiThiTraDungVoLoi() throws Exception {
        when(aiClient.score(anyString(), anyList(), anyList()))
                .thenThrow(new AiException("Chưa kết nối được dịch vụ AI.", null));
        score(register(newEmail()))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error.code").value("ai_unavailable"));
    }

    @Test
    void chamSoBoGuiCaCauChuaXacNhan() throws Exception {
        var token = register(newEmail());
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement(NAME, CONDITION, 1, QUOTE, SEVERITY,
                        "similar_contract_value", ">=", new BigDecimal("900000000"), "VND"))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        when(aiClient.score(anyString(), anyList(), anyList())).thenReturn(empty());

        var body = "{\"dossier_id\":\"%s\",\"preliminary\":true}".formatted(TENDER_ID);
        mvc.perform(json(SCORE, body).header("Authorization", token)).andExpect(status().isOk());

        assertThat(sentRequirements()).hasSize(1);
    }

    @Test
    void thieuMaHoSoThiBaoLoi() throws Exception {
        var token = register(newEmail());
        mvc.perform(json(SCORE, "{}").header("Authorization", token)).andExpect(status().isBadRequest());
        mvc.perform(post(SCORE)).andExpect(status().isUnauthorized());
    }

    private String confirmedRequirement(String token) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement(NAME, CONDITION, 1, QUOTE, SEVERITY,
                        "similar_contract_value", ">=", new BigDecimal("900000000"), "VND"))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        var id = requirementId(location, 0, token);
        review(id, "{\"confirmed\":true}", token).andExpect(status().isOk());
        return id;
    }

    private ResultActions score(String token) throws Exception {
        var body = "{\"dossier_id\":\"%s\"}".formatted(TENDER_ID);
        return mvc.perform(json(SCORE, body).header("Authorization", token));
    }

    @SuppressWarnings("unchecked")
    private List<ScoreInput.Threshold> sentRequirements() {
        ArgumentCaptor<List<ScoreInput.Threshold>> sent = ArgumentCaptor.forClass(List.class);
        verify(aiClient).score(eq(TENDER_ID.toString()), sent.capture(), anyList());
        return sent.getValue();
    }

    private static ScoreResult empty() {
        return new ScoreResult(TENDER_ID.toString(), List.of(), "can_bo_sung");
    }
}
