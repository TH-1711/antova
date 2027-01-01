package vn.antova.aihub.dto;

import java.time.Instant;

/** Trả lời của người dùng gửi sang ai-service, khớp UserReply. closingAt là giờ đóng thầu backend đang biết. */
public record AgentReply(String action, int version, String text, boolean acceptProblems, Instant closingAt) {}
