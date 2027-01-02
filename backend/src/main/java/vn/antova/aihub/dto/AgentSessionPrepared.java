package vn.antova.aihub.dto;

import java.util.UUID;

/** Kết quả bước chuẩn bị mở phiên. start trống khi ai-service đã có lượt chạy của phiên này. */
public record AgentSessionPrepared(UUID sessionId, AgentRunStart start) {}
