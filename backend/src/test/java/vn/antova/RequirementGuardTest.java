package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** M2-12, biên, lỗi và phân quyền của PATCH. Request bị từ chối thì dữ liệu không đổi. */
class RequirementGuardTest extends RequirementTestSupport {

    /** Độ dài cột trong 001-base.sql. */
    @ParameterizedTest
    @CsvSource({"name,300", "condition,1000"})
    void daiDungBangCotThiNhanDaiHonMotKyTuThiTuChoi(String field, int max) throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, text(field, "ạ".repeat(max + 1)), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details.length()").value(1))
                .andExpect(jsonPath("$.error.details[0].field").value(field))
                .andExpect(jsonPath("$.error.details[0].message").isNotEmpty());
        assertUntouched(id, token);

        review(id, text(field, "ạ".repeat(max)), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data." + field).value("ạ".repeat(max)))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(stored(id, token)).containsEntry(field, "ạ".repeat(max));
    }

    @ParameterizedTest
    @CsvSource({"name,''", "name,'   '", "name,'\\n\\t '", "condition,''", "condition,'   '"})
    void oRongHoacToanKhoangTrangThiTuChoi(String field, String value) throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, text(field, value), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details[0].field").value(field));

        assertUntouched(id, token);
    }

    @Test
    void haiOSaiThiBaoCaHaiO() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, "{\"name\":\" \",\"condition\":\"\"}", token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[?(@.field == 'name')]").isNotEmpty())
                .andExpect(jsonPath("$.error.details[?(@.field == 'condition')]").isNotEmpty());

        assertUntouched(id, token);
    }

    @Test
    void motOSaiThiOConLaiCungKhongDuocLuu() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, "{\"name\":\"Tên mới\",\"condition\":\" \"}", token).andExpect(status().isBadRequest());
        review(id, "{\"name\":", token).andExpect(status().isBadRequest());

        assertUntouched(id, token);
    }

    @Test
    void congTyKhacNhanKhongTimThayVaKhongDoiDuLieu() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var id = requirementId(extract(owner), 0, owner);

        review(id, "{}", stranger)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        review(id, text("name", "Bị sửa trộm"), stranger)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        assertUntouched(id, owner);

        // Đối chứng: 404 ở trên là do phân quyền, không phải do thiếu endpoint.
        review(id, "{}", owner).andExpect(status().isOk());
    }

    @Test
    void yeuCauKhongTonTaiThiKhongTimThay() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(UUID.randomUUID().toString(), "{}", token)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        assertUntouched(id, token);

        review(id, "{}", token).andExpect(status().isOk());
    }

    @Test
    void khongCoHoacSaiTokenThiBiChan() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);
        var url = "/api/v1/requirements/" + id;

        mvc.perform(json(patch(url), text("name", "Bị sửa trộm")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
        review(id, "{}", "Bearer abc.def.ghi").andExpect(status().isUnauthorized());
        assertUntouched(id, token);

        review(id, "{}", token).andExpect(status().isOk());
    }
}
