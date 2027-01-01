package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;
import vn.antova.common.persistence.AiMode;

/** Kết quả chấm lưu theo bid, và giai đoạn hồ sơ suy ra từ việc đã làm. */
class DossierScoreTest extends DossierTestSupport {

    private static final String NAME = "Hợp đồng tương tự";
    private static final String CONDITION = ">= 900.000.000 VND";
    private static final String QUOTE = "Có quy mô tối thiểu";
    private static final String SEVERITY = "Gây loại";

    @Test
    void luuLanChamMoiNhatVaDocLaiDuoc() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var id = confirmedRequirement(token);
        read(bid + "/score", token).andExpect(status().isNotFound());

        score(token, id, "khong_dat", "chua_nop_duoc");
        score(token, id, "dat", "san_sang_duyet");

        read(bid + "/score", token)
                .andExpect(jsonPath("$.data.dossier_id").value(TENDER_ID.toString()))
                .andExpect(jsonPath("$.data.conclusion").value("san_sang_duyet"))
                .andExpect(jsonPath("$.data.results.length()").value(1))
                .andExpect(jsonPath("$.data.results[0].requirement_id").value(id))
                .andExpect(jsonPath("$.data.results[0].status").value("dat"))
                .andExpect(jsonPath("$.data.results[0].missing_docs[1]").value("don_du_thau"))
                .andExpect(jsonPath("$.data.scoredAt").isNotEmpty());
    }

    @Test
    void daNopThiGiuKetQuaCu() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var id = confirmedRequirement(token);
        score(token, id, "dat", "san_sang_duyet");
        move(bid, "PREPARING", token);
        move(bid, "SUBMITTED", token);

        score(token, id, "khong_dat", "chua_nop_duoc");

        read(bid + "/score", token).andExpect(jsonPath("$.data.conclusion").value("san_sang_duyet"));
    }

    @Test
    void giaiDoanTheoViecDaLam() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        stageIs(bid, "DISCOVERED", token);
        var id = confirmedRequirement(token);
        stageIs(bid, "EVALUATING", token);
        move(bid, "PREPARING", token);
        stageIs(bid, "DRAFTING", token);
        score(token, id, "dat", "san_sang_duyet");
        stageIs(bid, "CHECKING", token);
        move(bid, "SUBMITTED", token);
        stageIs(bid, "LOCKED", token);
    }

    @Test
    void congTyKhacKhongDocDuocKetQuaVaGiaiDoan() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var bid = saveBid(owner);
        var id = confirmedRequirement(owner);
        score(owner, id, "dat", "san_sang_duyet");
        var theirs = saveBid(stranger);

        read(bid + "/score", stranger).andExpect(status().isNotFound());
        read(bid + "/stage", stranger).andExpect(status().isNotFound());
        score(stranger, id, "khong_dat", "chua_nop_duoc");
        read(theirs + "/score", stranger).andExpect(status().isNotFound());
        read(bid + "/score", owner).andExpect(jsonPath("$.data.conclusion").value("san_sang_duyet"));
    }

    private void stageIs(String bid, String stage, String token) throws Exception {
        read(bid + "/stage", token).andExpect(jsonPath("$.data.stage").value(stage));
    }

    private void score(String token, String id, String result, String conclusion) throws Exception {
        var row = new ScoreRow(id, result, "gay_loai", "Lý do", 1, List.of("bien_ban_nghiem_thu", "don_du_thau"));
        when(aiClient.score(anyString(), anyList(), anyList()))
                .thenReturn(new ScoreResult(TENDER_ID.toString(), List.of(row), conclusion));
        var body = "{\"dossier_id\":\"%s\"}".formatted(TENDER_ID);
        mvc.perform(json("/api/v1/score", body).header("Authorization", token)).andExpect(status().isOk());
    }

    private String confirmedRequirement(String token) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK,
                List.of(new ExtractedRequirement(NAME, CONDITION, 1, QUOTE, SEVERITY))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        String id = read(fetch(location, token), "$.data.requirements[0].id");
        var confirm = json(patch("/api/v1/requirements/" + id), "{\"confirmed\":true}");
        mvc.perform(confirm.header("Authorization", token)).andExpect(status().isOk());
        return id;
    }
}
