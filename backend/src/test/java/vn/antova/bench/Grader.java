package vn.antova.bench;

import java.util.List;
import vn.antova.bench.BenchData.Dossier;
import vn.antova.bench.BenchData.Requirement;

/**
 * Một bộ chấm cắm vào bộ đo. Muốn đo bộ chấm mới thì viết một lớp cài interface này rồi thêm vào
 * ScorerBench, không sửa phần đo. Nhận cả lô yêu cầu của một bộ hồ sơ để bộ LLM gọi mô hình một lần được.
 */
public interface Grader {

    String PASSED = "dat";
    String FAILED = "khong_dat";
    String UNCLEAR = "chua_ro";

    /** Tên in trong báo cáo. */
    String name();

    /** Trả đúng một kết luận cho mỗi yêu cầu, ghép bằng requirementId. */
    List<Verdict> grade(Dossier dossier, List<Requirement> requirements);

    /** action là việc người dùng cần làm, ví dụ tên giấy cần nộp. Chỉ bắt buộc khi chua_ro. */
    record Verdict(String requirementId, String status, String reason, String action) {}
}
