package vn.antova.aihub.dto;

import java.util.UUID;
import vn.antova.aihub.entity.AgentSessionKind;

/**
 * Kết quả bước chuẩn bị mở phiên. start trống khi ai-service đã có lượt chạy của phiên này. kind và
 * skippedRequirements để ghi lại được phiên, nếu nó bị bỏ trong lúc chờ ai-service nhận.
 */
public record AgentSessionPrepared(UUID sessionId, AgentSessionKind kind, int skippedRequirements, AgentRunStart start) {}
