package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Phân trang và tham số sai của danh sách báo sớm. */
class EarlyAlertPagingTest extends EarlyAlertTestSupport {

    @Test
    void phanTrangSauKhiLocVaGiuThuTu() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of(SOFTWARE), List.of(), null, null));
        insert(
                plan("KH-05").month(monthsAhead(3)),
                plan("KH-00").category(EQUIPMENT).month(thisMonth()),
                plan("KH-01").month(thisMonth()),
                plan("KH-03").month(monthsAhead(1)),
                plan("KH-02").month(monthsAhead(1)),
                plan("KH-04").month(monthsAhead(2)));

        assertPage(token, 1, List.of("KH-01", "KH-02"));
        assertPage(token, 2, List.of("KH-03", "KH-04"));
        assertPage(token, 3, List.of("KH-05"));
        assertPage(token, 4, List.of());
    }

    private void assertPage(String token, int page, List<String> expected) throws Exception {
        String[] params = {"page", String.valueOf(page), "perPage", "2"};
        assertThat(planCodes(token, params)).containsExactlyElementsOf(expected);
        list(ALERTS, token, params)
                .andExpect(jsonPath("$.meta.page").value(page))
                .andExpect(jsonPath("$.meta.perPage").value(2))
                .andExpect(jsonPath("$.meta.total").value(5))
                .andExpect(jsonPath("$.meta.totalPages").value(3));
    }

    @Test
    void khongGuiThamSoThiTrangMotHaiMuoiDong() throws Exception {
        var token = register(newEmail());
        insert(IntStream.rangeClosed(1, 21)
                .mapToObj(i -> plan("KH-%02d".formatted(i)))
                .toArray(Plan[]::new));

        assertThat(planCodes(token)).hasSize(20).startsWith("KH-01").endsWith("KH-20");
        assertThat(planCodes(token, "page", "2")).containsExactly("KH-21");
        list(ALERTS, token)
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.perPage").value(20))
                .andExpect(jsonPath("$.meta.total").value(21))
                .andExpect(jsonPath("$.meta.totalPages").value(2));
    }

    @Test
    void thamSoDungBangGioiHanThiDuocNhan() throws Exception {
        var token = register(newEmail());
        insert(plan("KH-01"));

        assertThat(planCodes(token, "perPage", "1")).containsExactly("KH-01");
        assertThat(planCodes(token, "perPage", "100")).containsExactly("KH-01");
        assertThat(planCodes(token, "page", "100000", "perPage", "100")).isEmpty();
    }

    @Test
    void thamSoNgoaiGioiHanHoacKhongPhaiSoThiBaoLoi400() throws Exception {
        var token = register(newEmail());

        assertBadParam(token, "page", "0");
        assertBadParam(token, "page", "-1");
        assertBadParam(token, "page", "100001");
        assertBadParam(token, "page", "abc");
        assertBadParam(token, "page", "1.5");
        assertBadParam(token, "perPage", "0");
        assertBadParam(token, "perPage", "101");
        assertBadParam(token, "perPage", "abc");
    }

    private void assertBadParam(String token, String name, String value) throws Exception {
        list(ALERTS, token, name, value)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").exists());
    }
}
