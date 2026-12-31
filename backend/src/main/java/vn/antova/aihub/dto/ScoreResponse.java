package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;
import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

/** Kết quả chấm một hồ sơ. Tên trường và giá trị khớp với Score trong frontend/src/lib/scores.ts. */
@JsonNaming(SnakeCaseStrategy.class)
public record ScoreResponse(UUID dossierId, List<Result> results, String conclusion) {

    /** severity là null khi đã đạt, hoặc khi giao diện nên hiện mức độ gốc của yêu cầu. */
    @JsonNaming(SnakeCaseStrategy.class)
    public record Result(
            UUID requirementId, String status, String severity, String reason, int page, List<String> missingDocs) {}
}
