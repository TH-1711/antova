package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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

    @Test
    void goiDaNopChuaTungKhoaVanDuyetKhoaVaTaiDuoc() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        upload(bid, "a.txt", text("A"), token).andExpect(status().isCreated());
        var drafts = draftAll(bid, token);
        move(bid, "SUBMITTED", token).andExpect(jsonPath("$.data.lockReason").value("SUBMITTED"));
        read(bid + "/locks", token).andExpect(jsonPath("$.data").isEmpty());

        approveAll(bid, drafts, token);
        var lockId = lockIdOf(lock(bid, token).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.warnings[0]").value("Hồ sơ chưa được chấm.")));
        read(bid, token).andExpect(jsonPath("$.data.lockReason").value("LOCKED"));
        var zip = unzip(read(bid + "/archive", token).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(zip).containsKeys("tep-dinh-kem/a.txt", "ban-nhap/don-du-thau.txt");

        unlock(bid, lockId, "{\"reason\":\"Xem lại\"}", token).andExpect(status().isOk());
        read(bid, token).andExpect(jsonPath("$.data.lockReason").value("SUBMITTED"));
        upload(bid, "b.txt", text("B"), token).andExpect(jsonPath("$.error.code").value("dossier_locked"));
    }

    @Test
    void moKhoaPhaiCoLyDoVaKhoaLaiRaPhienBanHaiKhongCanDuyetLai() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        approveAll(bid, draftAll(bid, token), token);
        var lockId = lockIdOf(lock(bid, token)
                .andExpect(jsonPath("$.data.lock.unlockedAt").value(nullValue()))
                .andExpect(jsonPath("$.data.lock.unlockReason").value(nullValue())));
        lock(bid, token).andExpect(jsonPath("$.error.code").value("dossier_locked"));
        approvePlan(bid, token).andExpect(jsonPath("$.error.code").value("dossier_locked"));
        for (var body : List.of("{}", "{\"reason\":\"  \"}", "{\"reason\":\"%s\"}".formatted("a".repeat(501)))) {
            unlock(bid, lockId, body, token).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("validation_error"))
                    .andExpect(jsonPath("$.error.details[0].field").value("reason"));
        }

        var stranger = register(newEmail());
        unlock(bid, lockId, "{\"reason\":\"x\"}", stranger).andExpect(status().isNotFound());
        lock(bid, stranger).andExpect(status().isNotFound());
        read(bid + "/locks", stranger).andExpect(status().isNotFound());

        unlock(bid, lockId, "{\"reason\":\"Sửa giá\"}", token)
                .andExpect(jsonPath("$.data.unlockReason").value("Sửa giá"));
        read(bid + "/archive", token).andExpect(jsonPath("$.error.code").value("dossier_not_locked"));
        approvals(bid, token).andExpect(jsonPath("$.data[?(@.gate == 4 && @.valid == true)]").isNotEmpty());
        lock(bid, token).andExpect(status().isCreated()).andExpect(jsonPath("$.data.lock.version").value(2));
        read(bid + "/locks", token)
                .andExpect(jsonPath("$.data[0].version").value(2))
                .andExpect(jsonPath("$.data[0].unlockedAt").value(nullValue()))
                .andExpect(jsonPath("$.data[1].version").value(1))
                .andExpect(jsonPath("$.data[1].unlockReason").value("Sửa giá"));
        unlock(bid, lockId, "{\"reason\":\"Lại\"}", token)
                .andExpect(jsonPath("$.error.code").value("lock_closed"));
    }

    @Test
    void truongPhongVaNhanVienChiXemVaTai() throws Exception {
        var admin = register(newEmail());
        var bid = readyBid(admin);
        var drafts = draftAll(bid, admin);
        approveAll(bid, drafts, admin);
        var lockId = lockIdOf(lock(bid, admin).andExpect(status().isCreated()));

        for (var member : List.of(leadOf(admin), staffOf(admin))) {
            mvc.perform(json(patch(drafts.getFirst()), "{\"approved\":false}").header("Authorization", member))
                    .andExpect(status().isForbidden());
            approvePlan(bid, member).andExpect(status().isForbidden());
            approveDossier(bid, member).andExpect(status().isForbidden());
            lock(bid, member).andExpect(status().isForbidden());
            unlock(bid, lockId, "{\"reason\":\"x\"}", member).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("forbidden"));
            approvals(bid, member).andExpect(status().isOk());
            read(bid + "/locks", member).andExpect(jsonPath("$.data[0].version").value(1));
            read(bid + "/archive", member).andExpect(status().isOk());
        }
    }

    @Test
    void banSoanLaiBiLoiThiBanDaDuyetVanKhoaDuoc() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        approveAll(bid, draftAll(bid, token), token);
        when(aiClient.writeDraft(anyString(), any(), anyList())).thenThrow(new IllegalStateException("AI lỗi"));

        assertThat(waitForStatus(redraft(bid, token), token)).isEqualTo("FAILED");

        approvals(bid, token).andExpect(jsonPath("$.data[?(@.valid == true)].id").value(
                org.hamcrest.Matchers.hasSize(5)));
        lock(bid, token).andExpect(status().isCreated());
    }

    @Test
    void dangSoanLaiThiCong4MatHieuLucVaKhongKhoaDuoc() throws Exception {
        var token = register(newEmail());
        var bid = readyBid(token);
        approveAll(bid, draftAll(bid, token), token);
        var release = new CountDownLatch(1);
        when(aiClient.writeDraft(anyString(), any(), anyList())).thenAnswer(call -> {
            release.await(30, TimeUnit.SECONDS);
            return new DraftResult(AiMode.MOCK, "Bản mới", List.of(new Source(1, "Câu trích")));
        });
        var running = redraft(bid, token);
        try {
            approvals(bid, token)
                    .andExpect(jsonPath("$.data[?(@.gate == 4 && @.valid == true)]").isEmpty())
                    .andExpect(jsonPath("$.data[?(@.gate == 3 && @.valid == true)].id").value(
                            org.hamcrest.Matchers.hasSize(3)));
            lock(bid, token).andExpect(jsonPath("$.error.code").value("draft_running"));
        } finally {
            release.countDown();
        }

        assertThat(waitForStatus(running, token)).isEqualTo("DONE");
        approvals(bid, token).andExpect(jsonPath("$.data[?(@.gate == 3 && @.valid == true)].id").value(
                org.hamcrest.Matchers.hasSize(2)));
        lock(bid, token).andExpect(jsonPath("$.error.code").value("draft_not_approved"));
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

    private void approveAll(String bid, List<String> drafts, String token) throws Exception {
        for (var draft : drafts) {
            approveDraft(draft, token);
        }
        approvePlan(bid, token).andExpect(status().isCreated());
        approveDossier(bid, token).andExpect(status().isCreated());
    }

    /** Soạn lại Đơn dự thầu, không chờ job xong. */
    private String redraft(String bid, String token) throws Exception {
        return mvc.perform(json(bid + "/drafts", "{\"kind\":\"COVER_LETTER\"}").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
    }

    private ResultActions unlock(String bid, String lockId, String body, String token) throws Exception {
        return mvc.perform(json(patch(bid + "/locks/" + lockId), body).header("Authorization", token));
    }

    private static String lockIdOf(ResultActions sealed) throws Exception {
        return read(sealed, "$.data.lock.id");
    }

    /** Vai nằm trong token, nên đổi vai xong phải đăng nhập lại mới đúng là trưởng phòng. */
    private String leadOf(String admin) throws Exception {
        var email = newEmail();
        var register = json("/api/v1/auth/register", invitation(email, inviteCodeOf(admin), ""));
        String id = read(mvc.perform(register), "$.data.user.id");
        String department = read(fetch("/api/v1/departments", admin), "$.data[0].id");
        var role = "{\"role\":\"LEAD\",\"departmentId\":\"%s\"}".formatted(department);
        mvc.perform(json(patch("/api/v1/members/" + id), role).header("Authorization", admin))
                .andExpect(status().isOk());
        var login = "{\"email\":\"%s\",\"password\":\"matkhau123\"}".formatted(email);
        var session = mvc.perform(json("/api/v1/auth/login", login))
                .andExpect(jsonPath("$.data.user.role").value("LEAD"));
        return "Bearer " + read(session, "$.data.token");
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
