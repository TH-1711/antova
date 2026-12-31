package vn.antova.bench;

import java.time.LocalDate;
import java.util.List;

/** Dạng dữ liệu của bộ đo. Tên trường trong JSON viết snake_case, xem seed/README.md. */
public final class BenchData {

    private BenchData() {}

    public record Dossier(
            String tenderId, String bidderName, List<Document> documents, List<Fact> facts) {}

    /** tenderId, bidderName, expiresOn chỉ có khi giấy tờ ghi ra, dùng để bắt ca nhầm đối tượng. */
    public record Document(
            String id, String type, String tenderId, String bidderName, LocalDate expiresOn, List<Page> pages) {}

    public record Page(int page, String text) {}

    /** value và unit giữ đúng như giấy tờ viết, chưa quy đổi. */
    public record Fact(String field, Object value, String unit, Evidence evidence) {}

    public record Evidence(String document, int page, String quote) {}

    /** field là null với yêu cầu phải đọc hiểu. file là tài liệu HSMT chứa câu trích. */
    public record Requirement(
            String id, String tenderId, String field, String label, String condition, String file, int page,
            String quote) {}

    public record Case(String id, String requirement, String expected, String why) {}

    /** Một bộ hồ sơ và các ca chấm trên nó. group là "mau" với ca mẫu, còn lại là nhóm biến thể. */
    public record BenchSet(String id, String group, Dossier dossier, List<Case> cases) {

        public boolean sample() {
            return group.equals(BenchLoader.SAMPLE);
        }
    }
}
