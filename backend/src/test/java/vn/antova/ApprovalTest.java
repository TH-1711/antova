package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.DraftResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.text.Hashes;

/** Duyệt cổng 2, 3, 4, khóa hồ sơ và tải bộ hồ sơ. */
class ApprovalTest extends DossierTestSupport {

    private static final List<String> KINDS = List.of("COVER_LETTER", "CAPABILITY", "TECHNICAL");

    @Test
    void khoaDuocSauKhiDuyetDuBaCongVaZipKhopMaBam() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        upload(bid, "a.txt", text("Bảo lãnh"), token).andExpect(status().isCreated());
        lock(bid, token).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("draft_not_approved"));

        var drafts = draftAll(bid, token);
        for (var draft : drafts) {
            approveDraft(draft, token);
        }
        read(bid + "/stage", token).andExpect(jsonPath("$.data.stage").value("AWAITING_APPROVAL"));
        lock(bid, token).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("plan_not_approved"));
        read(bid + "/archive", token).andExpect(jsonPath("$.error.code").value("dossier_not_locked"));

        approveDossier(bid, token).andExpect(jsonPath("$.error.code").value("plan_not_approved"));
        approvePlan(bid, token).andExpect(status().isCreated());
        lock(bid, token).andExpect(jsonPath("$.error.code").value("approval_required"));
        approveDossier(bid, token).andExpect(status().isCreated());
        lock(bid, token).andExpect(status().isCreated()).andExpect(jsonPath("$.data.lock.version").value(1));

        var zip = unzip(read(bid + "/archive", token).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(zip.keySet()).containsExactlyInAnyOrder("ban-nhap/don-du-thau.txt",
                "ban-nhap/nang-luc-kinh-nghiem.txt", "ban-nhap/de-xuat-ky-thuat.txt", "tep-dinh-kem/a.txt",
                "muc-luc.json");
        var manifest = new String(zip.get("muc-luc.json"), StandardCharsets.UTF_8);
        List<Map<String, String>> entries = JsonPath.read(manifest, "$.entries");
        assertThat(entries).hasSize(4).allSatisfy(
                e -> assertThat(Hashes.sha256(zip.get(e.get("path")))).isEqualTo(e.get("sha256")));
    }

    @Test
    void daSoanNhanSuThiPhaiDuyetCaMucDoMoiKhoaDuoc() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        for (var draft : draftAll(bid, token)) {
            approveDraft(draft, token);
        }
        var personnel = draft(bid, "PERSONNEL", token);
        approveDossier(bid, token).andExpect(jsonPath("$.error.code").value("draft_not_approved"));

        approveDraft(personnel, token);
        approvePlan(bid, token).andExpect(status().isCreated());
        approveDossier(bid, token).andExpect(status().isCreated());
        lock(bid, token).andExpect(status().isCreated());

        var zip = unzip(read(bid + "/archive", token).andReturn().getResponse().getContentAsByteArray());
        assertThat(zip).containsKey("ban-nhap/nhan-su-chu-chot.txt");
    }

    @Test
    void doiFileThiMatDuyetCuoiNhungGiuDuyetBanNhap() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        for (var draft : draftAll(bid, token)) {
            approveDraft(draft, token);
        }
        approvePlan(bid, token).andExpect(status().isCreated());
        approveDossier(bid, token).andExpect(status().isCreated());

        upload(bid, "moi.txt", text("Mới"), token).andExpect(status().isCreated());

        approvals(bid, token)
                .andExpect(jsonPath("$.data[?(@.gate == 4 && @.valid == true)]").isEmpty())
                .andExpect(jsonPath("$.data[?(@.gate == 2 && @.valid == true)]").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.gate == 3 && @.valid == true)].id").value(
                        org.hamcrest.Matchers.hasSize(3)));
        lock(bid, token).andExpect(jsonPath("$.error.code").value("approval_required"));
    }

    @Test
    void napHsmtMoiThiMoiLanDuyetHetHieuLuc() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        for (var draft : draftAll(bid, token)) {
            approveDraft(draft, token);
        }
        approvePlan(bid, token).andExpect(status().isCreated());
        approveDossier(bid, token).andExpect(status().isCreated());

        saveDocument(token, "HSMT đã sửa đổi");

        approvals(bid, token).andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.data[?(@.valid == true)]").isEmpty());
        approveDossier(bid, token).andExpect(jsonPath("$.error.code").value("draft_not_approved"));
    }

    @Test
    void duyetLaiCong2ThiPhaiDuyetLaiCong4() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        for (var draft : draftAll(bid, token)) {
            approveDraft(draft, token);
        }
        approvePlan(bid, token).andExpect(status().isCreated());
        approveDossier(bid, token).andExpect(status().isCreated());

        approvePlan(bid, token).andExpect(status().isCreated());

        approvals(bid, token)
                .andExpect(jsonPath("$.data[?(@.gate == 2 && @.valid == true)].id").value(
                        org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.gate == 4 && @.valid == true)]").isEmpty());
        lock(bid, token).andExpect(jsonPath("$.error.code").value("approval_required"));
    }

    @Test
    void staffKhongDuyetKhongKhoaVaCongTyKhacNhan404() throws Exception {
        var admin = register(newEmail());
        var bid = readyBid(admin);
        var draft = draftAll(bid, admin).getFirst();
        var staff = staffOf(admin);

        mvc.perform(json(patch(draft), "{\"approved\":true}").header("Authorization", staff))
                .andExpect(status().isForbidden());
        approvePlan(bid, staff).andExpect(status().isForbidden());
        approveDossier(bid, staff).andExpect(status().isForbidden());
        lock(bid, staff).andExpect(status().isForbidden());
        approvals(bid, staff).andExpect(status().isOk());

        var other = register(newEmail());
        approvals(bid, other).andExpect(status().isNotFound());
        approveDossier(bid, other).andExpect(status().isNotFound());
        read(bid + "/archive", other).andExpect(status().isNotFound());
    }

    private String readyBid(String token) throws Exception {
        saveDocument(token, "HSMT bản đầu");
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK,
                List.of(new ExtractedRequirement("Hợp đồng", ">= 900 triệu", 1, "Câu trích", "Gây loại"))));
        var extraction = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(extraction, token)).isEqualTo("DONE");
        var bid = saveBid(token);
        move(bid, "PREPARING", token);
        return bid;
    }

    private List<String> draftAll(String bid, String token) throws Exception {
        when(aiClient.writeDraft(anyString(), any(), anyList()))
                .thenReturn(new DraftResult(AiMode.MOCK, "Nội dung nháp", List.of(new Source(1, "Câu trích"))));
        var drafts = new java.util.ArrayList<String>();
        for (var kind : KINDS) {
            drafts.add(draft(bid, kind, token));
        }
        return drafts;
    }

    private String draft(String bid, String kind, String token) throws Exception {
        var body = "{\"kind\":\"%s\"}".formatted(kind);
        var draft = mvc.perform(json(bid + "/drafts", body).header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(draft, token)).isEqualTo("DONE");
        return draft;
    }

    private void approveDraft(String draft, String token) throws Exception {
        mvc.perform(json(patch(draft), "{\"approved\":true}").header("Authorization", token))
                .andExpect(status().isOk());
    }

    private ResultActions approvePlan(String bid, String token) throws Exception {
        return approve(bid, 2, token);
    }

    private ResultActions approveDossier(String bid, String token) throws Exception {
        return approve(bid, 4, token);
    }

    private ResultActions approve(String bid, int gate, String token) throws Exception {
        var body = "{\"bidId\":\"%s\",\"gate\":%d}".formatted(idOf(bid), gate);
        return mvc.perform(json("/api/v1/approvals", body).header("Authorization", token));
    }

    private ResultActions approvals(String bid, String token) throws Exception {
        return mvc.perform(get("/api/v1/approvals?bidId=" + idOf(bid)).header("Authorization", token));
    }

    private ResultActions lock(String bid, String token) throws Exception {
        return mvc.perform(post(bid + "/locks").header("Authorization", token));
    }

    private static String idOf(String bid) {
        return bid.substring(bid.lastIndexOf('/') + 1);
    }

    private static Map<String, byte[]> unzip(byte[] content) throws IOException {
        var files = new LinkedHashMap<String, byte[]>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), zip.readAllBytes());
            }
        }
        return files;
    }
}
