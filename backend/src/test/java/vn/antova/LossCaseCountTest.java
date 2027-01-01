package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Số ca trượt theo lĩnh vực, để danh sách hồ sơ ghi số ca tương tự. */
class LossCaseCountTest extends ApiTestSupport {

    private static final String COUNTS = "/api/v1/loss-cases/counts";

    @Test
    void demCaDungChungVaCaCuaCongTyMinh() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var body = "{\"title\":\"Ca A\",\"category\":\"Phần mềm\",\"reason\":\"Thiếu\",\"lesson\":\"Đủ\"}";
        mvc.perform(json("/api/v1/loss-cases", body).header("Authorization", owner)).andExpect(status().isCreated());

        assertThat(countOf("Phần mềm", owner)).containsExactly(2);
        assertThat(countOf("Phần mềm", stranger)).containsExactly(1);
        assertThat(countOf("Xây lắp", owner)).isEmpty();
    }

    @Test
    void canDangNhap() throws Exception {
        mvc.perform(get(COUNTS)).andExpect(status().isUnauthorized());
    }

    private List<Integer> countOf(String category, String token) throws Exception {
        var body = mvc.perform(get(COUNTS).header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data[?(@.category == '" + category + "')].count");
    }
}
