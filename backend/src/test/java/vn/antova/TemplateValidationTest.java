package vn.antova;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Đầu vào sai của mẫu kiểm: 400, và mẫu hoặc ca không thấy được: 404. */
class TemplateValidationTest extends TemplateTestSupport {

    @ParameterizedTest(name = "metric={0} group={1} op={2}")
    @CsvSource(nullValues = "-", textBlock = """
            tax_compliance,         -,           >=
            bid_validity,           -,           >=
            avg_revenue,            tai_chinh,   >=
            -,                      -,           -
            -,                      -,           >=
            avg_revenue,            -,           -
            avg_revenue,            -,           >
            avg_revenue,            -,           ==
            -,                      khong_co,    -
            -,                      tai_chinh,   >=
            """)
    void dieuKienSaiThiBaoLoiCaKhiSoanLanKhiSua(String metric, String group, String op) throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu đúng", REVENUE, ">=");
        var body = templateBody(SHARED_SOFTWARE_CASE, "Mẫu sai", metric, group, op);

        createTemplate(token, body).andExpect(status().isBadRequest());
        updateTemplate(token, id, body).andExpect(status().isBadRequest());

        templates(token)
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Mẫu đúng"))
                .andExpect(jsonPath("$.data[0].metric").value(REVENUE));
    }

    @Test
    void thieuTenTenTrongHoacTenQuaDaiThiBaoLoi() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu đúng", REVENUE, ">=");
        for (var title : new String[] {null, "   ", "a".repeat(201)}) {
            var body = templateBody(SHARED_SOFTWARE_CASE, title, REVENUE, null, ">=");
            createTemplate(token, body).andExpect(status().isBadRequest());
            updateTemplate(token, id, body).andExpect(status().isBadRequest());
        }
        templates(token).andExpect(jsonPath("$.meta.total").value(1));
    }

    @Test
    void thieuCaTruotThiBaoLoiCaKhongCoThiKhongTimThay() throws Exception {
        var token = register(newEmail());
        createTemplate(token, templateBody(null, "Mẫu", REVENUE, null, ">="))
                .andExpect(status().isBadRequest());
        createTemplate(token, templateBody(UUID.randomUUID().toString(), "Mẫu", REVENUE, null, ">="))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        templates(token).andExpect(jsonPath("$.meta.total").value(0));
    }

    @Test
    void duyetThieuCoApprovedHoacGhiChuQuaDaiThiBaoLoi() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");

        decide(token, id, "{}").andExpect(status().isBadRequest());
        decide(token, id, "{\"note\":\"Ổn\"}").andExpect(status().isBadRequest());
        var longNote = "{\"approved\":true,\"note\":\"%s\"}".formatted("a".repeat(501));
        decide(token, id, longNote).andExpect(status().isBadRequest());

        templates(token).andExpect(jsonPath("$.data[0].status").value("DRAFT"));
        pack(token, SOFTWARE).andExpect(jsonPath("$.data.version").value(0));
    }

    @Test
    void suaHoacDuyetMauKhongCoThiKhongTimThay() throws Exception {
        var token = register(newEmail());
        var unknown = UUID.randomUUID().toString();

        updateTemplate(token, unknown, templateBody(null, "Mẫu", REVENUE, null, ">="))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        decide(token, unknown, "{\"approved\":true}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }
}
