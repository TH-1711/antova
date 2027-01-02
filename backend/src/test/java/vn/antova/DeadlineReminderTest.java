package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class DeadlineReminderTest extends ApiTestSupport {

    private static final String KEY = "khoa-nhap-chi-dung-trong-test-0123456789";
    private static final String REMINDERS = "/api/v1/deadline-reminders";

    @Autowired
    JdbcTemplate jdbc;

    /** Các test khẩu vị đếm đúng năm gói mẫu, nên gói nhập ở đây phải được dọn. Lời nhắc xóa theo bid. */
    @AfterEach
    void removeImported() {
        jdbc.update("delete from bid where tender_id in (select id from tender where code = 'IB2600999101')");
        jdbc.update("delete from tender_decision where tender_id in (select id from tender where code = 'IB2600999101')");
        jdbc.update("delete from tender where code = 'IB2600999101'");
    }

    @Test
    void nhacGoiSapDongMotLanVaChiChoCongTyDangTheo() throws Exception {
        var token = register(newEmail());
        follow(token, "IB2600999101", Duration.ofDays(2));

        run(KEY);
        run(KEY);

        mvc.perform(get(REMINDERS).header("Authorization", token))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].daysMark").value(3));
        mvc.perform(get(REMINDERS).header("Authorization", register(newEmail())))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void goiDaNoGoThiKhongNhacVaBoNoGoThiNhacLai() throws Exception {
        var token = register(newEmail());
        follow(token, "IB2600999101", Duration.ofDays(2));
        run(KEY);
        var found = mvc.perform(get(REMINDERS).header("Authorization", token)).andReturn();
        String id = JsonPath.read(found.getResponse().getContentAsString(), "$.data[0].tenderId");
        var noGo = "/api/v1/tenders/" + id + "/no-go";

        mvc.perform(json(noGo, "{}").header("Authorization", token)).andExpect(status().isCreated());
        mvc.perform(get(REMINDERS).header("Authorization", token)).andExpect(jsonPath("$.data.length()").value(0));

        mvc.perform(delete(noGo).header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(get(REMINDERS).header("Authorization", token)).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void tokenNguoiDungKhongChayDuocLich() throws Exception {
        mvc.perform(post(REMINDERS + "/runs").header("Authorization", register(newEmail())))
                .andExpect(status().isUnauthorized());
    }

    private void run(String key) throws Exception {
        mvc.perform(post(REMINDERS + "/runs").header("X-Import-Key", key)).andExpect(status().isOk());
    }

    private void follow(String token, String code, Duration left) throws Exception {
        var row = """
                {"tenders":[{"code":"%s","name":"Gói sắp đóng","investor":"Bệnh viện A","category":"Phần mềm",
                 "province":"An Giang","estimatedPrice":1000000,"closingAt":"%s"}]}
                """.formatted(code, Instant.now().plus(left));
        mvc.perform(json("/api/v1/tender-imports", row).header("X-Import-Key", KEY)).andExpect(status().isOk());
        var found = mvc.perform(get("/api/v1/tenders").param("q", code).header("Authorization", token))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(found, "$.data[0].id");
        mvc.perform(post("/api/v1/tenders/" + id + "/bids").header("Authorization", token))
                .andExpect(status().isCreated());
    }
}
