package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Ảnh chụp một phiên agent. interaction là mức cao nhất trong các task: NONE, ANSWER hoặc DECISION.
 * skippedRequirements là số yêu cầu đã xác nhận nhưng không có nhóm nên không agent nào nhận.
 * lost là true khi ai-service không còn lượt chạy của phiên: không đọc được task nào, và phiên đang mở thì phải
 * mở lại. scoreWarning trống khi gói chưa chấm lần nào. plan và summary là kế hoạch và lời tổng kết của agent điều phối.
 */
public record AgentSessionResponse(
        UUID id, UUID bidId, String kind, String aiMode, boolean open, boolean lost, boolean busy, String interaction,
        int skippedRequirements, ScoreWarning scoreWarning, List<AgentRunView.Task> tasks,
        AgentRunView.Plan plan, AgentRunView.Summary summary, Instant createdAt) {

    /** Các yêu cầu mức gây loại đang không đạt theo lần chấm gần nhất. Chỉ để cảnh báo, không chặn soạn. */
    public record ScoreWarning(Instant scoredAt, List<Rejected> rejected) {}

    public record Rejected(String requirementId, String reason, int page) {}
}
