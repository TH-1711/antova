package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Lỗi tìm được khi phản biện M2-31. */
class CapabilityReviewTest extends CapabilityTestSupport {

    /** Giao diện hiện tại không gửi amount cho nhân sự và giấy tờ. */
    @Test
    void chiSoMatGiaTriViPutCuThiKhongDuocXacNhan() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());
        var id = factId(token, factWith("evidence", array(evidence(file, 1))));
        var request = json(put(CAPABILITIES + "/" + id), "{\"name\":\"Chỉ sửa tên\"}");
        mvc.perform(request.header("Authorization", token)).andExpect(status().isOk());

        confirm(id, token);

        Map<String, Object> fact = read(fetch(FACTS, token), "$.data[0]");
        assertThat(fact.get("confirmed").equals(true) && fact.get("value") == null)
                .as("chỉ số đã xác nhận mà không có giá trị: %s", fact)
                .isFalse();
    }

    @Test
    void postFileKhongPhaiMultipartThiBao4xx() throws Exception {
        var request = json(FILES, "{}").header("Authorization", register(newEmail()));

        mvc.perform(request).andExpect(status().is4xxClientError());
    }

    @Test
    void fieldRatDaiThiBao400ChuKhongSapRegex() throws Exception {
        var body = factWith("field", quoted("a" + ".a".repeat(100_000)));

        createFact(register(newEmail()), body).andExpect(status().isBadRequest());
    }
}
