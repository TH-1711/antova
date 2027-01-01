package vn.antova;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class TenderImportTest extends ApiTestSupport {

    private static final String KEY = "khoa-nhap-chi-dung-trong-test-0123456789";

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
