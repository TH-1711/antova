package vn.antova;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Soạn, xem danh sách và sửa mẫu kiểm. */
class TemplateApiTest extends TemplateTestSupport {

    @Test
    void soanMauTuCaTruotThiRaBanNhapVaLayLinhVucTuCa() throws Exception {
        var token = register(newEmail());
        var caseId = ownCase(token, "Ca doanh thu", HARDWARE);

        createTemplate(token, templateBody(caseId, "Kiểm doanh thu", REVENUE, null, ">="))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.lossCaseId").value(caseId))
                .andExpect(jsonPath("$.data.lossCaseTitle").value("Ca doanh thu"))
                .andExpect(jsonPath("$.data.category").value(HARDWARE))
                .andExpect(jsonPath("$.data.title").value("Kiểm doanh thu"))
                .andExpect(jsonPath("$.data.metric").value(REVENUE))
                .andExpect(jsonPath("$.data.requirementGroup").value(nullValue()))
                .andExpect(jsonPath("$.data.op").value(">="))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.data.decidedAt").value(nullValue()));
    }

    @Test
    void nhanDuNamChiSoVoiCaHaiPhepSoSanh() throws Exception {
        var token = register(newEmail());
        var metrics = List.of(REVENUE, "net_worth", SIMILAR, "similar_contract_count", "key_personnel_count");
        for (var metric : metrics) {
            for (var op : List.of(">=", "<=")) {
                createTemplate(token, templateBody(SHARED_SOFTWARE_CASE, "Mẫu", metric, null, op))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.data.metric").value(metric))
                        .andExpect(jsonPath("$.data.op").value(op));
            }
        }
    }

    @Test
    void nhanDuChinNhomYeuCauVaKhongCoPhepSoSanh() throws Exception {
        var token = register(newEmail());
        var groups = List.of("hop_le", "bao_dam_du_thau", "tai_chinh", "kinh_nghiem", "nhan_su", "ky_thuat",
                "tien_do", "bao_hanh", "giay_to");
        for (var group : groups) {
            createTemplate(token, templateBody(SHARED_SOFTWARE_CASE, "Mẫu nhóm", null, group, null))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.requirementGroup").value(group))
                    .andExpect(jsonPath("$.data.metric").value(nullValue()))
                    .andExpect(jsonPath("$.data.op").value(nullValue()))
                    .andExpect(jsonPath("$.data.category").value(SOFTWARE));
        }
    }

    @Test
    void tenDungHaiTramKyTuThiDuoc() throws Exception {
        var token = register(newEmail());
        createTemplate(token, templateBody(SHARED_SOFTWARE_CASE, "a".repeat(200), REVENUE, null, ">="))
                .andExpect(status().isCreated());
    }

    @Test
    void danhSachMoiNhatTruocVaPhanTrang() throws Exception {
        var token = register(newEmail());
        for (var title : List.of("Mẫu 1", "Mẫu 2", "Mẫu 3")) {
            metricTemplate(token, SHARED_SOFTWARE_CASE, title, REVENUE, ">=");
            Thread.sleep(5);
        }

        templates(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.perPage").value(10))
                .andExpect(jsonPath("$.meta.total").value(3))
                .andExpect(jsonPath("$.data[0].title").value("Mẫu 3"))
                .andExpect(jsonPath("$.data[2].title").value("Mẫu 1"));
        fetch(TEMPLATES + "?page=2&perPage=2", token)
                .andExpect(jsonPath("$.meta.totalPages").value(2))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Mẫu 1"));
        fetch(TEMPLATES + "?perPage=100", token).andExpect(status().isOk());
        fetch(TEMPLATES + "?perPage=0", token).andExpect(status().isBadRequest());
        fetch(TEMPLATES + "?perPage=101", token).andExpect(status().isBadRequest());
    }

    @Test
    void locTheoTrangThai() throws Exception {
        var token = register(newEmail());
        var approved = metricTemplate(token, SHARED_SOFTWARE_CASE, "Đã duyệt", REVENUE, ">=");
        var rejected = metricTemplate(token, SHARED_SOFTWARE_CASE, "Từ chối", REVENUE, ">=");
        metricTemplate(token, SHARED_SOFTWARE_CASE, "Nháp", REVENUE, ">=");
        approve(token, approved);
        reject(token, rejected);

        for (var expected : List.of(List.of("APPROVED", "Đã duyệt"), List.of("REJECTED", "Từ chối"),
                List.of("DRAFT", "Nháp"))) {
            fetch(TEMPLATES + "?status=" + expected.get(0), token)
                    .andExpect(jsonPath("$.meta.total").value(1))
                    .andExpect(jsonPath("$.data[0].title").value(expected.get(1)));
        }
    }

    @Test
    void moiVaiDangNhapDeuSoanDuocVaCaCongTyCungThay() throws Exception {
        var admin = register(newEmail());
        var caseId = ownCase(admin, "Ca chung công ty", SOFTWARE);
        metricTemplate(staffOf(admin), caseId, "Của nhân viên", REVENUE, ">=");
        metricTemplate(leadOf(admin), caseId, "Của trưởng phòng", REVENUE, ">=");

        templates(admin).andExpect(jsonPath("$.meta.total").value(2));
    }

    @Test
    void suaMauBiTuChoiThiVeNhapVaDoiDuocDieuKien() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Bản đầu", REVENUE, ">=");
        reject(token, id);

        updateTemplate(token, id, templateBody(null, "Bản sửa", null, "nhan_su", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.title").value("Bản sửa"))
                .andExpect(jsonPath("$.data.metric").value(nullValue()))
                .andExpect(jsonPath("$.data.op").value(nullValue()))
                .andExpect(jsonPath("$.data.requirementGroup").value("nhan_su"))
                .andExpect(jsonPath("$.data.lossCaseId").value(SHARED_SOFTWARE_CASE));
    }

    @Test
    void xoaCaGocThiMauVanConTenCaNhungMatLienKet() throws Exception {
        var token = register(newEmail());
        var caseId = ownCase(token, "Ca sẽ xóa", SOFTWARE);
        metricTemplate(token, caseId, "Mẫu còn lại", REVENUE, ">=");

        mvc.perform(delete(LOSS_CASES + "/" + caseId).header("Authorization", token))
                .andExpect(status().isNoContent());

        templates(token)
                .andExpect(jsonPath("$.data[0].lossCaseId").value(nullValue()))
                .andExpect(jsonPath("$.data[0].lossCaseTitle").value("Ca sẽ xóa"))
                .andExpect(jsonPath("$.data[0].category").value(SOFTWARE));
    }
}
