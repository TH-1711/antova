package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.DraftResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.DossierLockService;

/** Đang khóa hồ sơ thì mọi đường sửa hồ sơ trả 409, mở khóa thì dùng lại được. */
class DossierLockGuardTest extends DossierTestSupport {

    private static final String DRAFT = "{\"kind\":\"TECHNICAL\"}";

    @Autowired
    DossierLockService locks;

    @Test
    void dangKhoaThiKhongSuaFileVaKhongXoaGoi() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var body = upload(bid, "a.txt", text("A"), token).andReturn().getResponse().getContentAsString();
        var file = bid + "/files/" + JsonPath.read(body, "$.data.id");
        var user = DossierLockTest.userOf(token);
        var lockId = lock(user, bid);

        refused(upload(bid, "a.txt", text("B"), token));
        refused(upload(bid, "b.txt", text("B"), token));
        refused(mvc.perform(delete(file).header("Authorization", token)));
        refused(mvc.perform(delete(bid).header("Authorization", token)));

        locks.unlock(user, DossierLockTest.bidId(bid), lockId, "Sửa hồ sơ");
        mvc.perform(delete(file).header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(delete(bid).header("Authorization", token)).andExpect(status().isNoContent());
    }

    @Test
    void dangKhoaThiKhongSoanVaKhongDuyetBanNhap() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmedRequirement(token);
        when(aiClient.writeDraft(anyString(), any(), anyList()))
                .thenReturn(new DraftResult(AiMode.MOCK, "Nội dung", List.of(new Source(1, "Câu trích"))));
        var draft = mvc.perform(json(bid + "/drafts", DRAFT).header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(draft, token)).isEqualTo("DONE");
        var user = DossierLockTest.userOf(token);
        var lockId = lock(user, bid);

        refused(mvc.perform(json(bid + "/drafts", DRAFT).header("Authorization", token)));
        refused(review(draft, token));
        review(draft, register(newEmail())).andExpect(status().isNotFound());
        read(draft, token).andExpect(jsonPath("$.data.review").value("WAITING"));

        locks.unlock(user, DossierLockTest.bidId(bid), lockId, "Duyệt lại");
        review(draft, token).andExpect(jsonPath("$.data.review").value("APPROVED"));
    }

    @Test
    void dangKhoaThiKhongLuuChamVaHienDaKhoa() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var id = confirmedRequirement(token);
        score(token, id, "san_sang_duyet").andExpect(status().isOk());
        var user = DossierLockTest.userOf(token);
        var lockId = lock(user, bid);

        refused(score(token, id, "chua_nop_duoc"));
        read(bid + "/score", token).andExpect(jsonPath("$.data.conclusion").value("san_sang_duyet"));
        read(bid + "/stage", token).andExpect(jsonPath("$.data.stage").value("LOCKED"));
        read(bid, token).andExpect(jsonPath("$.data.dossierLocked").value(true));
        read("/api/v1/bids", token).andExpect(jsonPath("$.data[0].dossierLocked").value(true));

        locks.unlock(user, DossierLockTest.bidId(bid), lockId, "Chấm lại");
        read("/api/v1/bids", token).andExpect(jsonPath("$.data[0].dossierLocked").value(false));
        score(token, id, "chua_nop_duoc").andExpect(status().isOk());
        read(bid + "/score", token).andExpect(jsonPath("$.data.conclusion").value("chua_nop_duoc"));
    }

    @Test
    void lyDoKhoaPhanBietBanKhoaVoiTrangThaiDaNop() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        read(bid, token).andExpect(jsonPath("$.data.lockReason").isEmpty());

        var user = DossierLockTest.userOf(token);
        var lockId = lock(user, bid);
        read(bid, token).andExpect(jsonPath("$.data.lockReason").value("LOCKED"));
        locks.unlock(user, DossierLockTest.bidId(bid), lockId, "Nộp gói");

        for (var next : List.of("PREPARING", "SUBMITTED")) {
            var body = "{\"status\":\"%s\"}".formatted(next);
            mvc.perform(json(patch(bid), body).header("Authorization", token)).andExpect(status().isOk());
        }
        read(bid, token).andExpect(jsonPath("$.data.lockReason").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.dossierLocked").value(true));
    }

    private UUID lock(CurrentUser user, String bid) {
        return locks.lock(user, DossierLockTest.bidId(bid), "manifest").id();
    }

    private static void refused(ResultActions result) throws Exception {
        result.andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("dossier_locked"));
    }

    private ResultActions review(String draft, String token) throws Exception {
        return mvc.perform(json(patch(draft), "{\"approved\":true}").header("Authorization", token));
    }

    private ResultActions score(String token, String requirementId, String conclusion) throws Exception {
        var row = new ScoreRow(requirementId, "dat", "gay_loai", "Lý do", 1, List.of());
        when(aiClient.score(anyString(), anyList(), anyList()))
                .thenReturn(new ScoreResult(TENDER_ID.toString(), List.of(row), conclusion));
        var body = "{\"dossier_id\":\"%s\"}".formatted(TENDER_ID);
        return mvc.perform(json("/api/v1/score", body).header("Authorization", token));
    }

    private String confirmedRequirement(String token) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK,
                List.of(new ExtractedRequirement("Hợp đồng", ">= 900 triệu", 1, "Câu trích", "Gây loại"))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        String id = read(fetch(location, token), "$.data.requirements[0].id");
        var confirm = json(patch("/api/v1/requirements/" + id), "{\"confirmed\":true}");
        mvc.perform(confirm.header("Authorization", token)).andExpect(status().isOk());
        return id;
    }
}
