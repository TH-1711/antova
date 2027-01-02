package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.common.ai.AiClient.AnswerResult;
import vn.antova.common.persistence.AiMode;

/** TovaBot nhận các ca trượt mà công ty được thấy, để trả lời có rút kinh nghiệm. */
class LessonTest extends ApiTestSupport {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void guiCaCuaMinhVaCaDungChungKhongGuiCaCongTyKhac() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        addCase(owner, "Ca của chủ");
        addCase(stranger, "Ca của người lạ");

        var sent = askAndCapture(owner);

        assertThat(JsonPath.<List<String>>read(sent, "$[*].title"))
                .contains("Ca của chủ", "[Mẫu] Hợp đồng tương tự không đủ giá trị")
                .hasSize(4)
                .doesNotContain("Ca của người lạ");
        assertThat(JsonPath.<String>read(sent, "$[0].lesson")).isNotBlank();
    }

    @Test
    void khongCoCaNaoThiGuiDanhSachRong() throws Exception {
        var token = register(newEmail());
        var other = ExplanationTest.companyOf(register(newEmail()));
        var shared = jdbc.queryForList("select id from loss_case where company_id is null", UUID.class);
        try {
            // Dữ liệu demo luôn có ca dùng chung: tạm giao cho công ty khác để công ty này không thấy ca nào.
            shared.forEach(id -> jdbc.update("update loss_case set company_id = ? where id = ?", other, id));

            assertThat(askAndCapture(token)).isEqualTo("[]");
        } finally {
            shared.forEach(id -> jdbc.update("update loss_case set company_id = null where id = ?", id));
        }
    }

    /** Người dùng hỏi được về mọi lần trượt, kể cả thua giá, dù có nhiều ca khác mới hơn ở lĩnh vực khác. */
    @Test
    void caThuaGiaCungLinhVucVanToiTovaBotKhiCoNhieuCa() throws Exception {
        var token = register(newEmail());
        var company = ExplanationTest.companyOf(token);
        insert(company, "Thua giá", "Phần mềm", "PRICE", 0);
        for (int i = 1; i <= 35; i++) {
            insert(company, "Ca khác", "Xây lắp", null, i);
        }

        assertThat(JsonPath.<List<String>>read(askAndCapture(token), "$[*].title")).contains("Thua giá");
    }

    private void insert(UUID company, String title, String category, String cause, int minutes) {
        jdbc.update("""
                insert into loss_case (id, company_id, title, category, reason, lesson, created_at, cause)
                values (?, ?, ?, ?, 'Thiếu', 'Đủ', ?, ?)
                """, UUID.randomUUID(), company, title, category,
                Timestamp.from(Instant.now().plusSeconds(60L * minutes)), cause);
    }

    private void addCase(String token, String title) throws Exception {
        var body = """
                {"title":"%s","category":"Phần mềm","reason":"Thiếu","lesson":"Đủ"}
                """.formatted(title);
        mvc.perform(json("/api/v1/loss-cases", body).header("Authorization", token))
                .andExpect(status().isCreated());
    }

    /** Hỏi một câu, chờ xong rồi trả về JSON của danh sách ca trượt đã đưa cho AiClient. */
    private String askAndCapture(String token) throws Exception {
        when(aiClient.answer(any(), any(), anyString(), any(), anyList(), anyList()))
                .thenReturn(new AnswerResult(AiMode.MOCK, false, "Không thấy", List.of(), null, null));
        var bid = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var questions = "/api/v1/bids/" + JsonPath.read(bid, "$.data.id") + "/questions";
        var question = mvc.perform(json(questions, "{\"text\":\"Cần gì?\"}").header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(question, token)).isEqualTo("DONE");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<?>> lossCases = ArgumentCaptor.forClass(List.class);
        verify(aiClient).answer(any(), any(), anyString(), any(), anyList(), lossCases.capture());
        return JsonMapper.builder().build().writeValueAsString(lossCases.getValue());
    }
}
