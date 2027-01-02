package vn.antova.aihub.dto;

import java.util.UUID;

/** Lệnh trả lời đã sẵn sàng gửi sang ai-service: phiên nào, agent nào, nội dung gì. */
public record InfoAnswerPrepared(UUID sessionId, String agent, AgentReply reply) {}
