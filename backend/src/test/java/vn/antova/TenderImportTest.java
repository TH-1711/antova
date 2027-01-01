package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class TenderImportTest extends ApiTestSupport {

    private static final String KEY = "khoa-nhap-chi-dung-trong-test-0123456789";

    @Autowired
    JdbcTemplate jdbc;

    /** Database H2 dùng chung cả bộ test, để lại gói nhập thì test đếm gói demo bị lệch. */
    @AfterEach
    void removeImported() {
        jdbc.update("delete from tender where code like 'IB2600999%'");
    }

    @Test
    void importsNewTendersThenUpdatesThemByCode() throws Exception {
        send(KEY, tender("IB2600999001", "Gói nhập lần đầu", "900000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.created").value(1)).andExpect(jsonPath("$.data.updated").value(0));
        send(KEY, tender("IB2600999001", "Gói đã sửa tên", "950000000"))
                .andExpect(jsonPath("$.data.created").value(0)).andExpect(jsonPath("$.data.updated").value(1));

        mvc.perform(get("/api/v1/tenders").param("q", "IB2600999001").header("Authorization", register(newEmail())))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].name").value("Gói đã sửa tên"))
                .andExpect(jsonPath("$.data[0].estimatedPrice").value(950000000));
    }

    @Test
    void repeatedCodeInOneBatchKeepsTheLastOne() throws Exception {
        var rows = tender("IB2600999002", "Bản cũ", "1") + "," + tender("IB2600999002", "Bản mới", "2");
        send(KEY, rows).andExpect(status().isOk()).andExpect(jsonPath("$.data.created").value(1));
    }

    @Test
    void rejectsWrongKeyMissingKeyAndUserToken() throws Exception {
        var row = tender("IB2600999003", "Không được vào", "1");
        send("sai-khoa", row).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
        mvc.perform(json("/api/v1/tender-imports", body(row)).header("Authorization", register(newEmail())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsIncompleteTender() throws Exception {
        send(KEY, tender("IB2600999004", "", "1")).andExpect(status().isBadRequest());
        send(KEY, tender("IB2600999004", "Thiếu giá", "null")).andExpect(status().isBadRequest());
        send(KEY, "").andExpect(status().isBadRequest());
    }

    @Test
    void importKeyDoesNotOpenOtherEndpoints() throws Exception {
        mvc.perform(get("/api/v1/tenders").header("X-Import-Key", KEY)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsRequestWithoutKeyOrWithEmptyKey() throws Exception {
        var row = tender("IB2600999005", "Không được vào", "1");
        mvc.perform(json("/api/v1/tender-imports", body(row))).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
        send("", row).andExpect(status().isUnauthorized());
        assertThat(importedIds()).isEmpty();
    }

    @Test
    void sendingTheSameBatchTwiceAddsNothingAndKeepsIds() throws Exception {
        var rows = tender("IB2600999006", "Gói một", "1") + "," + tender("IB2600999007", "Gói hai", "2");
        send(KEY, rows).andExpect(jsonPath("$.data.created").value(2));
        var before = importedIds();
        send(KEY, rows).andExpect(jsonPath("$.data.created").value(0)).andExpect(jsonPath("$.data.updated").value(2));

        assertThat(before).hasSize(2);
        assertThat(importedIds()).containsExactlyElementsOf(before);
    }

    @Test
    void oneInvalidItemRejectsTheWholeBatch() throws Exception {
        var rows = tender("IB2600999008", "Hợp lệ", "1") + "," + tender("IB2600999009", "", "1");
        send(KEY, rows).andExpect(status().isBadRequest());
        assertThat(importedIds()).isEmpty();
    }

    @Test
    void acceptsFieldsAtTheColumnLimits() throws Exception {
        var row = tender("IB2600999" + "L".repeat(21), "n".repeat(500), "1")
                .replace("Bệnh viện A", "i".repeat(300)).replace("An Giang", "p".repeat(100));
        send(KEY, row).andExpect(status().isOk()).andExpect(jsonPath("$.data.created").value(1));

        send(KEY, tender("IB2600999" + "L".repeat(22), "Mã quá dài", "1")).andExpect(status().isBadRequest());
        send(KEY, tender("IB2600999010", "n".repeat(501), "1")).andExpect(status().isBadRequest());
    }

    @Test
    void takesABatchOf200ButNotMoreThan500() throws Exception {
        send(KEY, batch(200)).andExpect(status().isOk()).andExpect(jsonPath("$.data.created").value(200));
        send(KEY, batch(501)).andExpect(status().isBadRequest());
        assertThat(importedIds()).hasSize(200);
    }

    private List<UUID> importedIds() {
        return jdbc.queryForList("select id from tender where code like 'IB2600999%' order by code", UUID.class);
    }

    private static String batch(int size) {
        return IntStream.range(0, size)
                .mapToObj(i -> tender("IB2600999%04d".formatted(i), "Gói " + i, "1"))
                .collect(Collectors.joining(","));
    }

    private ResultActions send(String key, String rows) throws Exception {
        return mvc.perform(json(post("/api/v1/tender-imports"), body(rows)).header("X-Import-Key", key));
    }

    private static String body(String rows) {
        return "{\"tenders\":[" + rows + "]}";
    }

    private static String tender(String code, String name, String price) {
        return """
                {"code":"%s","name":"%s","investor":"Bệnh viện A","category":"Phần mềm","province":"An Giang",
                 "estimatedPrice":%s,"closingAt":"2027-01-06T02:00:00Z"}
                """.formatted(code, name, price);
    }
}
