package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** Đăng xuất làm mọi token đã cấp cho tài khoản hết dùng được, không ảnh hưởng tài khoản khác. */
class LogoutTest extends ApiTestSupport {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void dangXuatMotNoiThiMoiTokenCuaTaiKhoanBiTuChoi() throws Exception {
        var email = newEmail();
        var phone = register(email);
        var laptop = login(email);
        callWith(phone).andExpect(status().isOk());
        callWith(laptop).andExpect(status().isOk());

        logout(phone).andExpect(status().isNoContent()).andExpect(content().string(""));

        expectUnauthorized(callWith(phone));
        expectUnauthorized(callWith(laptop));
        expectUnauthorized(logout(phone));
    }

    @Test
    void dangNhapLaiSauDangXuatThiTokenMoiDungDuoc() throws Exception {
        var email = newEmail();
        var first = register(email);
        logout(first).andExpect(status().isNoContent());

        var second = login(email);
        callWith(second).andExpect(status().isOk());
        logout(second).andExpect(status().isNoContent());

        expectUnauthorized(callWith(first));
        expectUnauthorized(callWith(second));
        callWith(login(email)).andExpect(status().isOk());
    }

    @Test
    void taiKhoanKhacKhongBiDangXuat() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        logout(owner).andExpect(status().isNoContent());
        callWith(stranger).andExpect(status().isOk());
    }

    @Test
    void dangXuatKhongCoTokenThiBiTuChoi() throws Exception {
        expectUnauthorized(mvc.perform(post("/api/v1/auth/logout")));
    }

    /** Trả 401 thì giao diện sẽ xóa phiên mỗi khi database chập chờn, nên phải là 500 đúng vỏ. */
    @Test
    void databaseLoiKhiKiemTokenThiTra500DungVo() throws Exception {
        var token = register(newEmail());
        jdbc.execute("alter table app_user rename to app_user_tam");
        try {
            callWith(token).andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.error.code").value("internal_error"))
                    .andExpect(jsonPath("$.error.message").isNotEmpty())
                    .andExpect(jsonPath("$.error.details").isArray());
        } finally {
            jdbc.execute("alter table app_user_tam rename to app_user");
        }
        callWith(token).andExpect(status().isOk());
    }

    private ResultActions callWith(String token) throws Exception {
        return mvc.perform(get("/api/v1/tenders").header("Authorization", token));
    }

    private ResultActions logout(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/logout").header("Authorization", token));
    }

    private String login(String email) throws Exception {
        var body = mvc.perform(json("/api/v1/auth/login", """
                        {"email":"%s","password":"matkhau123"}
                        """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.data.token");
    }

    private static void expectUnauthorized(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"))
                .andExpect(jsonPath("$.error.message").isNotEmpty());
    }
}
