package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** facts gửi core giống lúc chấm: chỉ chỉ số năng lực đã xác nhận, của đúng công ty. */
class TemplateFactTest extends TemplateAlertSupport {

    private static final String FIELD_VALUE = "contract.similar_value";

    @Test
    void chiGuiChiSoNangLucDaXacNhanCuaCongTy() throws Exception {
        var other = register(newEmail());
        confirm(fact(other, "999"), other).andExpect(status().isOk());
        var token = register(newEmail());
        confirm(fact(token, "1200000000"), token).andExpect(status().isOk());
        fact(token, "5000000000");
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        confirmed(token, similar(1));
        stubScore(sent -> "dat");

        alerts(token, bidOf(token)).andExpect(status().isOk());

        assertThat(factsSentToCore()).singleElement().satisfies(n -> {
            assertThat(text(n, "field")).isEqualTo(FIELD_VALUE);
            assertThat(number(n, "value")).isEqualByComparingTo("1200000000");
        });
    }

    /** Chỉ số giá trị hợp đồng có minh chứng, chưa xác nhận. Trả id. */
    private String fact(String token, String value) throws Exception {
        var fact = validFact();
        fact.put("field", quoted(FIELD_VALUE));
        fact.put("value", value);
        fact.put("evidence", array(evidence(uploadedId(token, "hop-dong.pdf", pdf()), 1)));
        return factId(token, toJson(fact));
    }
}
