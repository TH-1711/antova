package vn.antova;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Kiểm dữ liệu nhập của chỉ số và giới hạn số mục. */
class CapabilityFactValidationTest extends CapabilityTestSupport {

    @ParameterizedTest
    @ValueSource(strings = {"kind", "name", "field", "value"})
    void thieuOBatBuocThiBaoValidationError(String key) throws Exception {
        var fact = validFact();
        fact.remove(key);

        assertInvalid(register(newEmail()), toJson(fact));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "name     | \"   \"",
        "value    | -1",
        "value    | 1.5",
        "value    | 1000000000000000000",
        "field    | \"company\"",
        "field    | \"Company.amount\"",
        "field    | \"company.amount2\"",
        "field    | \"company..amount\"",
        "field    | \".company.amount\"",
        "field    | \"company.amount.\"",
        "missingDocs | [\"Bien-Ban\"]",
        "missingDocs | [\"\"]"
    })
    void giaTriSaiThiBaoValidationError(String key, String rawJson) throws Exception {
        assertInvalid(register(newEmail()), factWith(key, rawJson));
    }

    @ParameterizedTest
    @CsvSource({"name,200", "detail,1000", "unit,20"})
    void chuoiDaiDungGioiHanThiNhanHonMotKyTuThiTuChoi(String key, int max) throws Exception {
        var token = register(newEmail());

        createFact(token, factWith(key, quoted("a".repeat(max)))).andExpect(status().isCreated());
        assertInvalid(token, factWith(key, quoted("a".repeat(max + 1))));
    }

    @Test
    void fieldToiDa60KyTuVaValueToiDa18ChuSo() throws Exception {
        var token = register(newEmail());

        createFact(token, factWith("field", quoted("a." + "b".repeat(58)))).andExpect(status().isCreated());
        assertInvalid(token, factWith("field", quoted("a." + "b".repeat(59))));
        createFact(token, factWith("value", "999999999999999999"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.value").value(999999999999999999L));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void trangNhoHon1ThiBaoValidationError(int page) throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());

        assertInvalid(token, factWith("evidence", array(evidence(file, page))));
    }

    @Test
    void toiDa20MinhChung() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());

        createFact(token, factWith("evidence", pages(file, 20))).andExpect(status().isCreated());
        assertInvalid(token, factWith("evidence", pages(file, 21)));
    }

    @Test
    void toiDa20GiayToConThieu() throws Exception {
        var token = register(newEmail());

        createFact(token, factWith("missingDocs", docs(20))).andExpect(status().isCreated());
        assertInvalid(token, factWith("missingDocs", docs(21)));
    }

    @Test
    void kindLaThiBaoUnknownKind() throws Exception {
        createFact(register(newEmail()), factWith("kind", quoted("LINH_TINH")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("unknown_kind"));
    }

    @Test
    void fileKhongTonTaiThi404VaKhongTaoChiSo() throws Exception {
        var token = register(newEmail());
        var items = array(evidence(UUID.randomUUID().toString(), 1));

        createFact(token, factWith("evidence", items)).andExpect(status().isNotFound());
        fetch(FACTS, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void gioiHan100MucMoiKindDungChungVoiEndpointCu() throws Exception {
        var token = register(newEmail());
        for (int i = 0; i < 99; i++) {
            oldItemId(token, "CONTRACT", "Mục " + i);
        }
        factId(token, toJson(validFact()));

        createFact(token, toJson(validFact()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("capability_limit"));
        createFact(token, factWith("kind", quoted("PRODUCT"))).andExpect(status().isCreated());
    }

    private void assertInvalid(String token, String body) throws Exception {
        createFact(token, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"));
    }

    private static String pages(String file, int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(page -> evidence(file, page))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String docs(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(i -> quoted("giay_to_" + i))
                .collect(Collectors.joining(",", "[", "]"));
    }
}
