package vn.antova.aihub.dto;

import java.time.Instant;

/**
 * Trả lời của người dùng gửi sang ai-service, khớp UserReply. closingAt là giờ đóng thầu backend đang biết.
 * score là đầu vào chấm lúc này: lượt soạn có thể chờ nhiều giờ, trong lúc đó công ty đã bổ sung chỉ số.
 */
public record AgentReply(
        String action, int version, String text, boolean acceptProblems, Instant closingAt, ScoreInput score) {}
