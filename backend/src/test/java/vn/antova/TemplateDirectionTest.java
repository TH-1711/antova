package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.antova.common.ai.AiClient.ExtractedRequirement;

/** Mẫu chỉ số và HSMT ghi ngược chiều nhau thì không gửi phép so, để không bao giờ ra đạt sai. */
class TemplateDirectionTest extends TemplateAlertSupport {

    private static final String REVERSED = "HSMT yêu cầu chiều ngược với phép so của mẫu, cần đọc lại.";

    @ParameterizedTest(name = "HSMT {0}, mẫu {1}, gửi core {2}")
    @CsvSource(nullValues = "-", textBlock = """
            >=,  >=,  >=
            <=,  <=,  <=
            ==,  >=,  >=
            ==,  <=,  <=
            -,   >=,  >=
            -,   <=,  <=
            >=,  <=,  -
            <=,  >=,  -
            """)
    void chiNguocChieuMoiBoPhepSoCuaMau(String asked, String templateOp, String sentOp) throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, templateOp));
        confirmed(token, new ExtractedRequirement("Yêu cầu 1", "Điều kiện", 1, "Câu trích 1", "Gây loại",
                SIMILAR, asked, new BigDecimal("900000000"), "VND", "kinh_nghiem", true, null));
        var bid = bidOf(token);
        stubScore(sent -> text(sent, "op") == null ? "chua_ro" : "khong_dat");

        var result = alerts(token, bid)
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].op").value(templateOp))
                .andExpect(jsonPath("$.data.alerts[0].status").value(sentOp == null ? "chua_ro" : "khong_dat"));
        var reason = "$.data.alerts[0].requirements[0].reason";
        if (sentOp == null) {
            result.andExpect(jsonPath(reason, startsWith(REVERSED)));
        } else {
            result.andExpect(jsonPath(reason).value("Lý do 1"));
        }

        assertThat(sentToCore()).singleElement().satisfies(n -> {
            assertThat(text(n, "op")).isEqualTo(sentOp);
            assertThat(number(n, "value")).isEqualByComparingTo("900000000");
        });
    }
}
