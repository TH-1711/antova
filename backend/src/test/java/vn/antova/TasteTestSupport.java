package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** Hàm dùng chung của các test khẩu vị và lọc cứng. Không khai thêm bean hay cấu hình. */
abstract class TasteTestSupport extends RoleTestSupport {

    static final String PROFILE = "/api/v1/profile";
    static final String TENDERS = "/api/v1/tenders";
    static final String REJECTED = TENDERS + "/rejected";

    // Mã 5 gói demo. ALL xếp theo hạn đóng thầu như máy chủ.
    static final String NETWORK = "IB2500123582"; // Thiết bị, Đà Nẵng, 3,2 tỷ
    static final String MONITORING = "IB2500124091"; // Dịch vụ, TP. Hồ Chí Minh, 2,45 tỷ
    static final String LICENSE = "IB2500123456"; // Phần mềm, Hà Nội, 1,8 tỷ
    static final String DOCUMENTS = "IB2500124377"; // Phần mềm, Cần Thơ, 1,25 tỷ
    static final String SERVER_ROOM = "IB2500125102"; // Xây lắp, Hải Phòng, 4,1 tỷ
    static final List<String> ALL = List.of(NETWORK, MONITORING, LICENSE, DOCUMENTS, SERVER_ROOM);

    @Autowired
    JdbcTemplate jdbc;

    static String profile(List<String> categories, List<String> provinces, Long minPrice, Long maxPrice) {
        return "{\"categories\":%s,\"provinces\":%s,\"minPrice\":%s,\"maxPrice\":%s}"
                .formatted(jsonList(categories), jsonList(provinces), minPrice, maxPrice);
    }

    static String priceRange(Long minPrice, Long maxPrice) {
        return profile(List.of(), List.of(), minPrice, maxPrice);
    }

    static String jsonList(List<String> values) {
        return values.stream().map(TasteTestSupport::jsonText).collect(Collectors.joining(",", "[", "]"));
    }

    static String jsonText(String value) {
        if (value == null) {
            return "null";
        }
        return quoted(value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r"));
    }

    ResultActions save(String token, String body) throws Exception {
        return mvc.perform(json(put(PROFILE), body).header("Authorization", token));
    }

    void saved(String token, String body) throws Exception {
        save(token, body).andExpect(status().isOk());
    }

    Map<String, Object> profileOf(String token) throws Exception {
        return read(fetch(PROFILE, token).andExpect(status().isOk()), "$.data");
    }

    /** Gọi danh sách gói với tham số theo cặp tên, giá trị. */
    ResultActions list(String url, String token, String... params) throws Exception {
        var request = get(url).header("Authorization", token);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }

    List<String> codes(String url, String token, String... params) throws Exception {
        return read(list(url, token, params).andExpect(status().isOk()), "$.data[*].code");
    }

    /** Mã gói bị loại, kèm các lý do dạng "CODE|message" theo đúng thứ tự máy chủ trả. */
    Map<String, List<String>> rejected(String token) throws Exception {
        List<Map<String, Object>> rows = read(list(REJECTED, token).andExpect(status().isOk()), "$.data");
        var result = new LinkedHashMap<String, List<String>>();
        rows.forEach(row -> result.put((String) row.get("code"), reasons(row.get("reasons"))));
        return result;
    }

    List<String> match(String token, String tenderId) throws Exception {
        var response = fetch(TENDERS + "/" + tenderId + "/match", token).andExpect(status().isOk());
        return reasons(read(response, "$.data.reasons"));
    }

    String tenderId(String code) {
        return jdbc.queryForObject("select id from tender where code = ?", UUID.class, code).toString();
    }

    UUID companyOf(String token) throws Exception {
        return UUID.fromString(read(fetch(ME, token), "$.data.companyId"));
    }

    /** Các dòng tender_rejection của công ty, dạng "mã gói|CODE|message". */
    List<String> stored(String token) throws Exception {
        var sql = "select t.code, r.code, r.message from tender_rejection r"
                + " join tender t on t.id = r.tender_id where r.company_id = ?";
        return jdbc.query(
                sql,
                (rs, i) -> rs.getString(1) + "|" + rs.getString(2) + "|" + plainSpaces(rs.getString(3)),
                companyOf(token));
    }

    static String category(String name) {
        return "CATEGORY|Lĩnh vực " + name + " chưa được chọn";
    }

    static String province(String name) {
        return "PROVINCE|Địa bàn " + name + " chưa được chọn";
    }

    static String priceLow(String amount) {
        return "PRICE_LOW|Giá gói thấp hơn mức " + amount + " ₫";
    }

    static String priceHigh(String amount) {
        return "PRICE_HIGH|Giá gói cao hơn mức " + amount + " ₫";
    }

    @SuppressWarnings("unchecked")
    private static List<String> reasons(Object value) {
        return ((List<Map<String, String>>) value).stream()
                .map(r -> r.get("code") + "|" + plainSpaces(r.get("message")))
                .toList();
    }

    /** Dấu cách trước ₫ là loại nào cũng được. */
    private static String plainSpaces(String text) {
        return text.replace('\u00a0', ' ').replace('\u202f', ' ');
    }
}
