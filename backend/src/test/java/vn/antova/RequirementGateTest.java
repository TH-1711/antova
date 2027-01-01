package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import vn.antova.aihub.dto.BidContext;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.common.ai.AiClient.DraftResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.ai.AiClient.Unproven;
import vn.antova.common.persistence.AiMode;

/** M2-13: câu trượt cổng chống bịa vẫn được lưu, phải sửa mới xác nhận được, và không làm căn cứ cho AI. */
class RequirementGateTest extends RequirementTestSupport {

    private static final String WRONG = "Ngưỡng sai";
    private static final String UNPROVEN = "Câu bịa";
    private static final String REASON = "Ngưỡng 99 không có trong câu trích.";

    @Test
    void cauTruotVanDuocLuuKemLyDo() throws Exception {
        var token = register(newEmail());
        var location = extractWith(token, passed(), wrong());

        mvc.perform(get(location).header("Authorization", token))
                .andExpect(jsonPath("$.data.requirements.length()").value(3))
                .andExpect(jsonPath("$.data.requirements[0].guardPassed").value(true))
                .andExpect(jsonPath("$.data.requirements[0].guardReason").isEmpty())
                .andExpect(jsonPath("$.data.requirements[1].guardPassed").value(false))
                .andExpect(jsonPath("$.data.requirements[1].guardReason").value(REASON))
                .andExpect(jsonPath("$.data.requirements[1].group").value("bao_dam_du_thau"))
                .andExpect(jsonPath("$.data.requirements[2].name").value(UNPROVEN))
                .andExpect(jsonPath("$.data.requirements[2].condition").value("Cần đọc lại trang gốc."))
                .andExpect(jsonPath("$.data.requirements[2].severity").value("Cần làm rõ"))
                .andExpect(jsonPath("$.data.requirements[2].guardPassed").value(false));
    }

    @Test
    void xacNhanCauTruotChuaSuaThiTuChoiVaKhongLuu() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extractWith(token, passed(), wrong()), 1, token);

        for (var body : List.of("{}", "{\"confirmed\":true}", "{\"name\":\"%s\"}".formatted(WRONG))) {
            review(id, body, token)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("requirement_guard"));
        }
        assertThat(stored(id, token)).containsEntry("confirmed", false).containsEntry("edited", false);

        review(id, "{\"confirmed\":false}", token).andExpect(status().isOk());
    }

    @Test
    void suaRoiThiXacNhanDuocNhungVanGiuDauTruot() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extractWith(token, passed(), wrong()), 1, token);

        review(id, text("condition", ">= 90 ngày"), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.guardPassed").value(false));
    }

    @Test
    void chiDoiTenThiVanBiChanVaTraDieuKienCuThiChanLai() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extractWith(token, passed(), wrong()), 1, token);

        review(id, text("name", "Tên khác"), token)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("requirement_guard"));
        review(id, text("condition", ">= 90 ngày"), token).andExpect(status().isOk());
        review(id, text("condition", ">= 99 ngày"), token).andExpect(status().isConflict());
        assertThat(stored(id, token)).containsEntry("condition", ">= 90 ngày");
    }

    @Test
    void cauTruotChiVaoNguCanhAiSauKhiSuaVaXacNhan() throws Exception {
        var token = register(newEmail());
        var location = extractWith(token, passed(), wrong());
        var bid = saveBid(token);
        when(aiClient.writeDraft(anyString(), any(), anyList())).thenReturn(
                new DraftResult(AiMode.API, "Nội dung", List.of(new Source(1, QUOTE))));

        assertThat(namesSentToAi(bid, token)).containsExactly(NAME);

        var id = requirementId(location, 1, token);
        review(id, "{\"condition\":\">= 90 ngày\",\"confirmed\":false}", token).andExpect(status().isOk());
        assertThat(namesSentToAi(bid, token)).containsExactly(NAME);

        review(id, "{}", token).andExpect(status().isOk());
        assertThat(namesSentToAi(bid, token)).containsExactly(NAME, WRONG);
    }

    @Test
    void chiCoCauTruotThiChuaSoanDuoc() throws Exception {
        var token = register(newEmail());
        extractWith(token, wrong());

        mvc.perform(json(saveBid(token) + "/drafts", "{\"kind\":\"TECHNICAL\"}").header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("no_requirements"));
    }

    private static ExtractedRequirement passed() {
        return new ExtractedRequirement(NAME, CONDITION, 1, QUOTE, SEVERITY);
    }

    private static ExtractedRequirement wrong() {
        return new ExtractedRequirement(WRONG, ">= 99 ngày", 2, "Hiệu lực 90 ngày", SEVERITY,
                "bid_validity", ">=", BigDecimal.valueOf(99), "ngay", "bao_dam_du_thau", false, REASON);
    }

    /** Một câu trong needsReview ở trang 3 đi kèm mọi lần trích. */
    private String extractWith(String token, ExtractedRequirement... items) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(
                AiMode.API, List.of(items), List.of(new Unproven(UNPROVEN, 3, "Câu không có thật", "Không thấy."))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        return location;
    }

    private String saveBid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }

    /** Soạn một bản nháp rồi trả tên các yêu cầu đã gửi cho AI ở lần đó. */
    private List<String> namesSentToAi(String bid, String token) throws Exception {
        Mockito.clearInvocations(aiClient);
        var location = mvc.perform(json(bid + "/drafts", "{\"kind\":\"TECHNICAL\"}").header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        var context = ArgumentCaptor.forClass(Object.class);
        Mockito.verify(aiClient).writeDraft(anyString(), context.capture(), anyList());
        return ((BidContext) context.getValue()).requirements().stream().map(RequirementResponse::name).toList();
    }
}
