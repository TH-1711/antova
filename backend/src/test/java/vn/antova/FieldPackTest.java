package vn.antova;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Gói lĩnh vực: mỗi phiên bản là ảnh chụp các mẫu đã duyệt, bản cũ không bao giờ đổi. */
class FieldPackTest extends TemplateTestSupport {

    @Test
    void chuaCoBanNaoThiPhienBanKhong() throws Exception {
        var token = register(newEmail());
        metricTemplate(token, SHARED_SOFTWARE_CASE, "Còn nháp", REVENUE, ">=");

        pack(token, SOFTWARE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.category").value(SOFTWARE))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.data.publishedAt").value(nullValue()))
                .andExpect(jsonPath("$.data.checks.length()").value(0));
    }

    @Test
    void duyetRaBanMotDuyetThemRaBanHaiBanMotGiuNguyen() throws Exception {
        var token = register(newEmail());
        var caseId = ownCase(token, "Ca gốc", SOFTWARE);
        var first = metricTemplate(token, caseId, "Mẫu chỉ số", SIMILAR, "<=");
        var second = groupTemplate(token, caseId, "Mẫu nhóm", "nhan_su");

        approve(token, first);
        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.publishedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.checks.length()").value(1))
                .andExpect(jsonPath("$.data.checks[0].templateId").value(first))
                .andExpect(jsonPath("$.data.checks[0].title").value("Mẫu chỉ số"))
                .andExpect(jsonPath("$.data.checks[0].metric").value(SIMILAR))
                .andExpect(jsonPath("$.data.checks[0].requirementGroup").value(nullValue()))
                .andExpect(jsonPath("$.data.checks[0].op").value("<="))
                .andExpect(jsonPath("$.data.checks[0].lossCaseId").value(caseId))
                .andExpect(jsonPath("$.data.checks[0].lossCaseTitle").value("Ca gốc"));

        approve(token, second);
        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.checks.length()").value(2))
                .andExpect(jsonPath("$.data.checks[1].templateId").value(second))
                .andExpect(jsonPath("$.data.checks[1].requirementGroup").value("nhan_su"))
                .andExpect(jsonPath("$.data.checks[1].metric").value(nullValue()));
        pack(token, SOFTWARE, 1)
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.checks.length()").value(1))
                .andExpect(jsonPath("$.data.checks[0].templateId").value(first));
    }

    @Test
    void mauTrongGoiXepTheoThuTuDuyetKhongTheoThuTuSoan() throws Exception {
        var token = register(newEmail());
        var writtenFirst = metricTemplate(token, SHARED_SOFTWARE_CASE, "Soạn trước", REVENUE, ">=");
        var writtenLater = metricTemplate(token, SHARED_SOFTWARE_CASE, "Soạn sau", SIMILAR, ">=");

        approve(token, writtenLater);
        Thread.sleep(5);
        approve(token, writtenFirst);

        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.checks[0].title").value("Soạn sau"))
                .andExpect(jsonPath("$.data.checks[1].title").value("Soạn trước"));
    }

    @Test
    void suaRoiDuyetLaiKhongLamDoiBanCu() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Tên cũ", REVENUE, ">=");
        approve(token, id);
        reject(token, id);
        updateTemplate(token, id, templateBody(null, "Tên mới", SIMILAR, null, "<="))
                .andExpect(status().isOk());
        approve(token, id);

        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.checks[0].title").value("Tên mới"))
                .andExpect(jsonPath("$.data.checks[0].metric").value(SIMILAR));
        pack(token, SOFTWARE, 1)
                .andExpect(jsonPath("$.data.checks[0].title").value("Tên cũ"))
                .andExpect(jsonPath("$.data.checks[0].metric").value(REVENUE))
                .andExpect(jsonPath("$.data.checks[0].op").value(">="));
    }

    @Test
    void moiLinhVucMotChuoiPhienBanRieng() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Phần mềm 1", REVENUE, ">="));
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Phần mềm 2", SIMILAR, ">="));

        approve(token, metricTemplate(token, SHARED_HARDWARE_CASE, "Thiết bị 1", REVENUE, ">="));

        pack(token, HARDWARE)
                .andExpect(jsonPath("$.data.category").value(HARDWARE))
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.checks.length()").value(1))
                .andExpect(jsonPath("$.data.checks[0].title").value("Thiết bị 1"));
        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.checks.length()").value(2));
    }

    @Test
    void xoaCaGocThiGoiVanGiuMauVaTenCa() throws Exception {
        var token = register(newEmail());
        var caseId = ownCase(token, "Ca sẽ xóa", SOFTWARE);
        approve(token, metricTemplate(token, caseId, "Mẫu còn chạy", REVENUE, ">="));

        mvc.perform(delete(LOSS_CASES + "/" + caseId).header("Authorization", token))
                .andExpect(status().isNoContent());

        pack(token, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.checks[0].title").value("Mẫu còn chạy"))
                .andExpect(jsonPath("$.data.checks[0].lossCaseTitle").value("Ca sẽ xóa"));
    }

    @Test
    void thieuLinhVucThiBaoLoiPhienBanKhongCoThiKhongTimThay() throws Exception {
        var token = register(newEmail());
        fetch(PACKS, token).andExpect(status().isBadRequest());
        pack(token, SOFTWARE, 1).andExpect(status().isNotFound());

        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">="));
        pack(token, SOFTWARE, 1).andExpect(status().isOk());
        pack(token, SOFTWARE, 99).andExpect(status().isNotFound());
        pack(token, HARDWARE, 1).andExpect(status().isNotFound());
    }
}
