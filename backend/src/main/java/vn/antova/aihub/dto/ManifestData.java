package vn.antova.aihub.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.antova.aihub.entity.DraftKind;

/** Dạng JSON của những thứ được băm khi duyệt. Đổi thứ tự hay tên trường là mọi lần duyệt cũ hết hiệu lực. */
public final class ManifestData {

    private ManifestData() {}

    public record Rule(UUID id, String name, String condition, int page, boolean confirmed) {}

    /** Kế hoạch soạn được duyệt ở cổng 2. unmet là null khi hồ sơ chưa được chấm hoặc điểm đã cũ. */
    public record Plan(
            String documentSha256, String requirementsSha256, List<DraftKind> sections, List<String> unmet) {}

    public record Fact(String field, BigDecimal value, String unit, LocalDate expiresOn, List<String> missingDocs) {}

    /** Cũng là nội dung file kết quả chấm trong zip. */
    public record ScoreFile(String conclusion, Instant scoredAt, List<Check> results) {}

    public record Check(
            String requirementId, String status, String severity, String reason, Integer page,
            List<String> missingDocs) {}
}
