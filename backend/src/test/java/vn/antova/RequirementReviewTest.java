package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** M2-12, luồng đúng: xác nhận, sửa, tải lại và trích lại. */
class RequirementReviewTest extends RequirementTestSupport {

    @Test
    void yeuCauMoiTrichChuaXacNhanChuaSua() throws Exception {
        var token = register(newEmail());
        var location = extract(token);

        mvc.perform(get(TENDER + "/extractions").header("Authorization", token))
                .andExpect(jsonPath("$.data[0].requirements[0].confirmed").value(false))
                .andExpect(jsonPath("$.data[0].requirements[0].edited").value(false))
                .andExpect(jsonPath("$.data[0].requirements[1].confirmed").value(false))
                .andExpect(jsonPath("$.data[0].requirements[1].edited").value(false));
        mvc.perform(get(location).header("Authorization", token))
                .andExpect(jsonPath("$.data.requirements[0].confirmed").value(false))
                .andExpect(jsonPath("$.data.requirements[0].edited").value(false));
    }

    @Test
    void xacNhanTraDuTruongVaChiDoiDungYeuCauDo() throws Exception {
        var token = register(newEmail());
        var location = extract(token);
        var id = requirementId(location, 0, token);
        var other = requirementId(location, 1, token);

        review(id, "{}", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.name").value(NAME))
                .andExpect(jsonPath("$.data.condition").value(CONDITION))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.quote").value(QUOTE))
                .andExpect(jsonPath("$.data.severity").value(SEVERITY))
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.edited").value(false));
        review(id, "{}", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.edited").value(false));

        assertThat(stored(id, token)).containsEntry("confirmed", true).containsEntry("edited", false);
        assertThat(stored(other, token)).containsEntry("confirmed", false).containsEntry("edited", false);
    }

    @Test
    void guiLaiDungNoiDungCuThiKhongTinhLaSua() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, "{\"name\":\"%s\",\"condition\":\"%s\"}".formatted(NAME, CONDITION), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.edited").value(false));
    }

    @Test
    void chiSuaTenThiDieuKienGiuNguyen() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, text("name", "Tên đã sửa"), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Tên đã sửa"))
                .andExpect(jsonPath("$.data.condition").value(CONDITION))
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.edited").value(true));

        assertThat(stored(id, token))
                .containsEntry("name", "Tên đã sửa")
                .containsEntry("condition", CONDITION)
                .containsEntry("confirmed", true)
                .containsEntry("edited", true);
    }

    @Test
    void daSuaThiGiuDauDaSua() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, text("condition", ">= 1 tỷ"), token)
                .andExpect(jsonPath("$.data.name").value(NAME))
                .andExpect(jsonPath("$.data.edited").value(true));
        review(id, "{}", token)
                .andExpect(jsonPath("$.data.condition").value(">= 1 tỷ"))
                .andExpect(jsonPath("$.data.edited").value(true));
        review(id, text("condition", ">= 1 tỷ"), token)
                .andExpect(jsonPath("$.data.edited").value(true));
        review(id, text("condition", CONDITION), token)
                .andExpect(jsonPath("$.data.condition").value(CONDITION))
                .andExpect(jsonPath("$.data.edited").value(true));

        assertThat(stored(id, token)).containsEntry("confirmed", true).containsEntry("edited", true);
    }

    @Test
    void khongSuaDuocTrangCauTrichVaMucDo() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);
        var body = """
                {"page":99,"quote":"Câu khác","severity":"Nhẹ","edited":true,"originalName":"Giả","originalCondition":"Giả"}
                """;

        review(id, body, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.quote").value(QUOTE))
                .andExpect(jsonPath("$.data.severity").value(SEVERITY))
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.edited").value(false));

        assertThat(stored(id, token))
                .containsEntry("originalName", null)
                .containsEntry("originalCondition", null)
                .containsEntry("page", 1)
                .containsEntry("quote", QUOTE)
                .containsEntry("severity", SEVERITY);
    }

    @Test
    void trichLaiThiYeuCauMoiChuaXacNhanConBanCuGiuNguyen() throws Exception {
        var token = register(newEmail());
        var oldId = requirementId(extract(token), 0, token);
        review(oldId, text("name", "Tên đã sửa"), token).andExpect(status().isOk());

        var newId = requirementId(extract(token), 0, token);

        assertThat(newId).isNotEqualTo(oldId);
        assertUntouched(newId, token);
        assertThat(stored(oldId, token))
                .containsEntry("name", "Tên đã sửa")
                .containsEntry("confirmed", true)
                .containsEntry("edited", true);
    }
}
