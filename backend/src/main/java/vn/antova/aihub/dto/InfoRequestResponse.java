package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Một việc cần bổ sung: agent của phiên agentSessionId dừng ở bản taskVersion và chờ người trả lời questions.
 * askedAgents là các agent đã được hỏi trước mà không có dữ liệu. notifiedAt trống nghĩa là chưa báo cho ai.
 * answeredBy trống khi việc được trả lời trong phiên mà không rõ người trả lời.
 */
public record InfoRequestResponse(
        UUID id, UUID bidId, UUID agentSessionId, String agent, int taskVersion, String status,
        List<Question> questions, List<String> askedAgents, Instant createdAt, Instant answeredAt, UUID answeredBy,
        Instant notifiedAt) {

    public record Question(String capabilityKind, String question, Integer page) {}
}
