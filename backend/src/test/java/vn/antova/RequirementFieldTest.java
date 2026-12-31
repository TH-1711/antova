package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.antova.aihub.entity.RequirementField;

/** Loại yêu cầu (field): lưu từ lần trích, người dùng sửa được, chỉ nhận mã trong danh sách. */
class RequirementFieldTest extends RequirementTestSupport {

    private static final String OTHER = "bid_security.days";

    @Test
    void trichXongGiuLoaiDungVaDeTrongLoaiLa() throws Exception {
        var token = register(newEmail());
        var location = extract(token);

        assertThat(stored(requirementId(location, 0, token), token)).containsEntry("field", FIELD);
        assertThat(stored(requirementId(location, 1, token), token))
                .containsEntry("field", null)
                .containsEntry("edited", false);
    }

    @ParameterizedTest
    @EnumSource(RequirementField.class)
    void luuDuocMoiLoaiTrongDanhSach(RequirementField field) throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 1, token);

        review(id, text("field", field.code()), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.field").value(field.code()));

        assertThat(stored(id, token)).containsEntry("field", field.code());
    }

    @Test
    void suaLoaiTinhLaSuaYeuCauVaGiuLoaiAiChon() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, text("field", OTHER), token).andExpect(status().isOk());
        review(id, text("field", "bid.validity_days"), token).andExpect(status().isOk());

        assertThat(stored(id, token))
                .containsEntry("field", "bid.validity_days")
                .containsEntry("confirmed", true)
                .containsEntry("edited", true)
                .containsEntry("name", NAME)
                .containsEntry("originalName", NAME)
                .containsEntry("originalCondition", CONDITION)
                .containsEntry("originalField", FIELD);
    }

    @Test
    void chuoiRongThiBoPhanLoai() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, text("field", ""), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.field").value(nullValue()))
                .andExpect(jsonPath("$.data.edited").value(true));

        assertThat(stored(id, token)).containsEntry("field", null).containsEntry("originalField", FIELD);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"field\":null}", "{\"field\":\"" + FIELD + "\"}", "{\"confirmed\":true}"})
    void khongGuiNullHoacGuiLaiLoaiCuThiKhongTinhLaSua(String body) throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, body, token).andExpect(status().isOk());

        assertThat(stored(id, token)).containsEntry("field", FIELD).containsEntry("edited", false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"loai.la", "BID_SECURITY_DAYS", "bid_security"})
    void ngoaiDanhSachThiTuChoiVaKhongLuuOKhac(String field) throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, "{\"name\":\"Tên mới\",\"field\":\"%s\"}".formatted(field), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details.length()").value(1))
                .andExpect(jsonPath("$.error.details[0].field").value("field"))
                .andExpect(jsonPath("$.error.details[0].message").value("Chọn loại yêu cầu có trong danh sách."));

        assertUntouched(id, token);
    }

    @Test
    void congTyKhacSuaLoaiThiKhongTimThay() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var id = requirementId(extract(owner), 0, owner);

        review(id, text("field", OTHER), stranger)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));

        assertUntouched(id, owner);
    }

    @Test
    void chiHaiLoaiGiayToKyThuatCanDocNoiDung() {
        assertThat(Arrays.stream(RequirementField.values()).filter(RequirementField::needsReading))
                .containsExactlyInAnyOrder(
                        RequirementField.DOC_TECH_STATEMENT, RequirementField.DOC_TECHNICAL_EVIDENCE);
    }
}
