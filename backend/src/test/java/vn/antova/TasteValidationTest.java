package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Body sai bị từ chối, khẩu vị và lý do loại cũ giữ nguyên. */
class TasteValidationTest extends TasteTestSupport {

    private static final long TOO_BIG = 1_000_000_000_000_000L;
    private static final String GOOD = profile(List.of("Phần mềm"), List.of("Hà Nội"), 1L, 2_000_000_000L);

    @Test
    void minLonHonMaxThiBaoLoiOGiaCaoNhat() throws Exception {
        var token = withProfile();

        save(token, priceRange(2L, 1L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details.length()").value(1))
                .andExpect(jsonPath("$.error.details[0].field").value("maxPrice"))
                .andExpect(jsonPath("$.error.details[0].message")
                        .value("Giá cao nhất phải lớn hơn hoặc bằng giá thấp nhất."));
    }

    @Test
    void giaAmHoacQua15ChuSoThiBiTuChoi() throws Exception {
        var token = withProfile();

        assertRejected(token, priceRange(-1L, null), "minPrice");
        assertRejected(token, priceRange(null, -1L), "maxPrice");
        assertRejected(token, priceRange(TOO_BIG, null), "minPrice");
        assertRejected(token, priceRange(null, TOO_BIG), "maxPrice");
    }

    @Test
    void giaKhongPhaiSoNguyenThiBiTuChoi() throws Exception {
        var token = withProfile();

        for (var value : List.of("1.5", "\"abc\"", "99999999999999999999999")) {
            assertBadRequest(token, "{\"categories\":[],\"provinces\":[],\"minPrice\":" + value + "}");
        }
    }

    @Test
    void thieuDanhSachThiBiTuChoi() throws Exception {
        var token = withProfile();

        assertRejected(token, "{\"provinces\":[]}", "categories");
        assertRejected(token, "{\"categories\":[]}", "provinces");
        assertRejected(token, "{\"categories\":null,\"provinces\":[]}", "categories");
        assertRejected(token, "{\"categories\":[],\"provinces\":null}", "provinces");
        assertBadRequest(token, "{}");
        assertBadRequest(token, "{");
        assertBadRequest(token, "");
    }

    @Test
    void danhSachQuaDaiThiBiTuChoi() throws Exception {
        var token = withProfile();

        assertRejected(token, profile(names(21), List.of(), null, null), "categories");
        assertRejected(token, profile(List.of(), names(65), null, null), "provinces");
    }

    @Test
    void phanTuTrongQuaDaiHoacCoXuongDongThiBiTuChoi() throws Exception {
        var token = withProfile();

        for (var bad : Arrays.asList("", "   ", null, "a".repeat(51), "a\nb", "a\rb")) {
            var body = profile(Arrays.asList("Phần mềm", bad), List.of(), null, null);
            assertRejected(token, body, "categories");
        }
        for (var bad : Arrays.asList("", "   ", null, "a".repeat(101), "a\nb", "a\rb")) {
            var body = profile(List.of(), Arrays.asList("Hà Nội", bad), null, null);
            assertRejected(token, body, "provinces");
        }
    }

    @Test
    void danhSachVaPhanTuDungBangGioiHanThiLuuDuoc() throws Exception {
        var token = register(newEmail());
        var categories = IntStream.range(0, 20).mapToObj(i -> "%02d".formatted(i) + "ạ".repeat(48)).toList();
        var provinces = IntStream.range(0, 64).mapToObj(i -> "%02d".formatted(i) + "ạ".repeat(98)).toList();

        saved(token, profile(categories, provinces, null, null));

        assertThat(profileOf(token))
                .containsEntry("categories", categories)
                .containsEntry("provinces", provinces);
    }

    /** NUL làm Postgres báo lỗi còn H2 thì nhận, nên phải được bỏ trước khi lưu. */
    @Test
    void kyTuNulVaKhoangTrangLaDuocLamSachTruocKhiLuu() throws Exception {
        var token = register(newEmail());
        var body = "{\"categories\":[\"Phần\\u0000 mềm\",\"\\u00a0Dịch vụ\\ufeff\",\"Thiết bị\\n\"],"
                + "\"provinces\":[],\"minPrice\":1e9}";

        saved(token, body);

        assertThat(profileOf(token)).containsEntry("categories", List.of("Phần mềm", "Dịch vụ", "Thiết bị"));
        assertThat(((Number) profileOf(token).get("minPrice")).longValue()).isEqualTo(1_000_000_000L);
    }

    /** Công ty đã có khẩu vị và lý do loại, để kiểm tra body sai không làm mất. */
    private String withProfile() throws Exception {
        var token = register(newEmail());
        saved(token, GOOD);
        return token;
    }

    private void assertRejected(String token, String body, String field) throws Exception {
        List<String> fields = read(assertBadRequest(token, body), "$.error.details[*].field");
        assertThat(fields).as(body).isNotEmpty().allMatch(f -> f.startsWith(field));
    }

    private ResultActions assertBadRequest(String token, String body) throws Exception {
        Map<String, Object> before = profileOf(token);
        var rows = stored(token);

        var result = save(token, body).andExpect(status().isBadRequest());

        assertThat(profileOf(token)).as(body).isEqualTo(before);
        assertThat(stored(token)).as(body).isNotEmpty().containsExactlyInAnyOrderElementsOf(rows);
        return result;
    }

    private static List<String> names(int count) {
        return IntStream.range(0, count).mapToObj(i -> "Mục " + i).toList();
    }
}
