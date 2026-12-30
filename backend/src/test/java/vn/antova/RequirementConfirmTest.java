package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** M2-12: cờ confirmed gửi lên, và giá trị AI trích ban đầu (originalName, originalCondition). */
class RequirementConfirmTest extends RequirementTestSupport {

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"confirmed\":null}", "{\"confirmed\":true}"})
    void khongGuiNullHoacTrueDeuLaXacNhan(String body) throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);
        review(id, "{\"confirmed\":false}", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmed").value(false));
        assertUntouched(id, token);

        review(id, body, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.originalName").value(nullValue()))
                .andExpect(jsonPath("$.data.originalCondition").value(nullValue()));
        assertThat(stored(id, token)).containsEntry("confirmed", true).containsEntry("edited", false);
    }

    @Test
    void boXacNhanGiuNguyenNoiDungDaSuaVaDauDaSua() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);
        review(id, text("name", "Tên đã sửa"), token).andExpect(status().isOk());

        review(id, "{\"confirmed\":false}", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmed").value(false))
                .andExpect(jsonPath("$.data.edited").value(true));

        assertThat(stored(id, token))
                .containsEntry("name", "Tên đã sửa")
                .containsEntry("confirmed", false)
                .containsEntry("edited", true)
                .containsEntry("originalName", NAME)
                .containsEntry("originalCondition", CONDITION);
        review(id, "{}", token)
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.edited").value(true));
    }

    @Test
    void vuaSuaVuaBoXacNhan() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        review(id, "{\"condition\":\">= 1 tỷ\",\"confirmed\":false}", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.condition").value(">= 1 tỷ"))
                .andExpect(jsonPath("$.data.confirmed").value(false))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.data.originalName").value(NAME))
                .andExpect(jsonPath("$.data.originalCondition").value(CONDITION));
    }

    @Test
    void cacLanSuaSauKhongGhiDeGiaTriAiTrich() throws Exception {
        var token = register(newEmail());
        var location = extract(token);
        var id = requirementId(location, 0, token);
        var other = requirementId(location, 1, token);

        review(id, text("name", "Lần 1"), token).andExpect(status().isOk());
        review(id, text("condition", "Lần 2"), token).andExpect(status().isOk());
        review(id, "{\"name\":\"Lần 3\",\"condition\":\"Lần 3\"}", token)
                .andExpect(jsonPath("$.data.originalName").value(NAME))
                .andExpect(jsonPath("$.data.originalCondition").value(CONDITION));
        review(id, "{\"name\":\"%s\",\"condition\":\"%s\"}".formatted(NAME, CONDITION), token)
                .andExpect(jsonPath("$.data.edited").value(true));

        assertThat(stored(id, token))
                .containsEntry("originalName", NAME)
                .containsEntry("originalCondition", CONDITION);
        assertThat(stored(other, token))
                .containsEntry("originalName", null)
                .containsEntry("originalCondition", null);
    }

    @Test
    void boXacNhanBiTuChoiThiVanConXacNhan() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var id = requirementId(extract(owner), 0, owner);
        review(id, "{}", owner).andExpect(status().isOk());

        review(id, "{\"confirmed\":false}", stranger).andExpect(status().isNotFound());
        review(id, "{\"name\":\" \",\"confirmed\":false}", owner).andExpect(status().isBadRequest());
        review(id, "{\"confirmed\":\"abc\"}", owner).andExpect(status().isBadRequest());

        assertThat(stored(id, owner)).containsEntry("confirmed", true).containsEntry("edited", false);
    }
}
