package vn.antova;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Duyệt, bỏ duyệt và quyền duyệt. Mỗi lần tập mẫu đã duyệt đổi thì có một bản gói mới. */
class TemplateReviewTest extends TemplateTestSupport {

    @Test
    void duyetGhiTrangThaiGhiChuVaThoiDiem() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");

        decide(token, id, "{\"approved\":true,\"note\":\"Đã đối chiếu\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.note").value("Đã đối chiếu"))
                .andExpect(jsonPath("$.data.decidedAt").isNotEmpty());
    }

    @Test
    void duyetLaiMauDaDuyetKhongTaoBanMoi() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");
        approve(token, id);

        decide(token, id, "{\"approved\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.checks.length()").value(1));
        pack(token, SOFTWARE, 2).andExpect(status().isNotFound());
    }

    @Test
    void tuChoiBanNhapKhongTaoBanNaoVaSauDoVanDuyetDuoc() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");

        decide(token, id, "{\"approved\":false,\"note\":\"Chưa đúng\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.note").value("Chưa đúng"));
        pack(token, SOFTWARE).andExpect(jsonPath("$.data.version").value(0));

        approve(token, id);
        templates(token).andExpect(jsonPath("$.data[0].status").value("APPROVED"));
        pack(token, SOFTWARE).andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    void boDuyetThiPhatHanhBanMoiKhongConMauDo() throws Exception {
        var token = register(newEmail());
        var first = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu A", REVENUE, ">=");
        var second = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu B", SIMILAR, ">=");
        approve(token, first);
        approve(token, second);

        decide(token, first, "{\"approved\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.checks.length()").value(1))
                .andExpect(jsonPath("$.data.checks[0].templateId").value(second));
        pack(token, SOFTWARE, 2).andExpect(jsonPath("$.data.checks.length()").value(2));
    }

    @Test
    void boDuyetMauCuoiCungThiBanMoiRong() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");
        approve(token, id);

        reject(token, id);

        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.publishedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.checks.length()").value(0));
    }

    @Test
    void suaMauDaDuyetThiBiChan() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");
        approve(token, id);

        updateTemplate(token, id, templateBody(null, "Đổi lén", SIMILAR, null, "<="))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("template_approved"));

        templates(token)
                .andExpect(jsonPath("$.data[0].title").value("Mẫu"))
                .andExpect(jsonPath("$.data[0].metric").value(REVENUE))
                .andExpect(jsonPath("$.data[0].status").value("APPROVED"));
    }

    @Test
    void nhanVienVaTruongPhongKhongDuyetVaKhongBoDuyetDuoc() throws Exception {
        var admin = register(newEmail());
        var draft = metricTemplate(admin, SHARED_SOFTWARE_CASE, "Nháp", REVENUE, ">=");
        var approved = metricTemplate(admin, SHARED_SOFTWARE_CASE, "Đã duyệt", SIMILAR, ">=");
        approve(admin, approved);

        for (var token : new String[] {staffOf(admin), leadOf(admin)}) {
            decide(token, draft, "{\"approved\":true}")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("forbidden"));
            decide(token, approved, "{\"approved\":false}").andExpect(status().isForbidden());
        }

        fetch(TEMPLATES + "?status=DRAFT", admin).andExpect(jsonPath("$.data[0].id").value(draft));
        fetch(TEMPLATES + "?status=APPROVED", admin).andExpect(jsonPath("$.data[0].id").value(approved));
        pack(admin, SOFTWARE).andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    void nhanVienVanDocDuocGoiLinhVuc() throws Exception {
        var admin = register(newEmail());
        approve(admin, metricTemplate(admin, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">="));

        pack(staffOf(admin), SOFTWARE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));
    }
}
