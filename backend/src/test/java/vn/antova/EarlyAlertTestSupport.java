package vn.antova;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;

/** Hàm dùng chung của các test báo sớm. Không khai thêm bean hay cấu hình. */
abstract class EarlyAlertTestSupport extends TasteTestSupport {

    static final String ALERTS = "/api/v1/early-alerts";
    static final String SOFTWARE = "Phần mềm";
    static final String EQUIPMENT = "Thiết bị";
    static final String SERVICE = "Dịch vụ";
    static final String HANOI = "Hà Nội";
    static final String DANANG = "Đà Nẵng";

    /** Database dùng chung giữa các test, nên mỗi test bắt đầu với hai bảng trống, bỏ cả dữ liệu mẫu. */
    @BeforeEach
    void emptyEarlyAlertTables() {
        jdbc.update("delete from procurement_plan");
        jdbc.update("delete from field_pack_item");
    }

    /** Ngày đầu tháng hiện tại theo giờ Việt Nam. */
    static LocalDate thisMonth() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).withDayOfMonth(1);
    }

    static LocalDate monthsAhead(int months) {
        return thisMonth().plusMonths(months);
    }

    /** Mặc định: Phần mềm, Hà Nội, 1,8 tỷ, tháng sau, chưa có thông báo mời thầu, dữ liệu mẫu. */
    static Plan plan(String code) {
        return new Plan(code);
    }

    void insert(Plan... plans) {
        var sql = "insert into procurement_plan (id, plan_code, name, investor, category, province,"
                + " estimated_price, expected_month, source_url, sample, tender_id)"
                + " values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        for (var p : plans) {
            jdbc.update(
                    sql, p.id, p.code, "Kế hoạch " + p.code, "Chủ đầu tư " + p.code, p.category, p.province,
                    p.price, p.month, p.sourceUrl, p.sample, p.tenderId);
        }
    }

    void prepare(String category, int sortOrder, String task, boolean sample) {
        jdbc.update(
                "insert into field_pack_item (id, category, sort_order, task, sample) values (?, ?, ?, ?, ?)",
                UUID.randomUUID(), category, sortOrder, task, sample);
    }

    List<String> planCodes(String token, String... params) throws Exception {
        return read(list(ALERTS, token, params).andExpect(status().isOk()), "$.data[*].planCode");
    }

    List<Map<String, Object>> alerts(String token) throws Exception {
        return read(list(ALERTS, token).andExpect(status().isOk()), "$.data");
    }

    static final class Plan {
        final UUID id = UUID.randomUUID();
        private final String code;
        private String category = SOFTWARE;
        private String province = HANOI;
        private long price = 1_800_000_000L;
        private LocalDate month = monthsAhead(1);
        private String sourceUrl;
        private boolean sample = true;
        private UUID tenderId;

        private Plan(String code) {
            this.code = code;
        }

        Plan category(String value) {
            category = value;
            return this;
        }

        Plan province(String value) {
            province = value;
            return this;
        }

        Plan price(long value) {
            price = value;
            return this;
        }

        Plan month(LocalDate value) {
            month = value;
            return this;
        }

        Plan realFrom(String url) {
            sourceUrl = url;
            sample = false;
            return this;
        }

        Plan tender(UUID value) {
            tenderId = value;
            return this;
        }
    }
}
