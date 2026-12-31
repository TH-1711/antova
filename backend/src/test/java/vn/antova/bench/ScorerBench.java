package vn.antova.bench;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Lệnh đo (npm run do). Tên lớp không kết thúc bằng Test nên npm test không chạy, và ở đây không có
 * ngưỡng nào làm đỏ build. Đo bộ chấm mới thì thay CurrentRuleGrader bên dưới.
 */
class ScorerBench {

    @Test
    void chayDo() throws IOException {
        Grader grader = new CurrentRuleGrader();
        var outcomes = BenchReport.run(grader, BenchLoader.sets(), BenchLoader.requirements());
        Files.writeString(Path.of("target", "do-luong.txt"), BenchReport.format(grader, outcomes));
    }
}
