package vn.antova.common.ai;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import vn.antova.common.web.ApiException;

/**
 * Đổi lỗi có mã của một lượt agent bên ai-service thành lỗi của backend. Lời báo là tiếng Việt do ai-service
 * viết sẵn cho người dùng. Lỗi không có mã thì để AiClient báo như mọi lệnh AI khác.
 */
final class AgentRunError {

    private static final int MAX_PROBLEMS = 3;
    private static final String STATE_CHANGED = "agent_state_changed";
    private static final Map<String, String> CODES = Map.of(
            "ALREADY_RUNNING", "ai_running",
            "WRONG_STATE", STATE_CHANGED,
            "DRAFT_CHANGED", STATE_CHANGED,
            "QUESTIONS_OPEN", STATE_CHANGED,
            "NO_QUESTIONS", STATE_CHANGED,
            "RUN_NOT_FOUND", "not_found",
            "AGENT_NOT_FOUND", "not_found",
            "DATABASE_REQUIRED", "ai_unavailable");

    private record Body(Detail detail) {}

    private record Detail(String code, String message, List<Problem> problems) {}

    private record Problem(String text) {}

    private AgentRunError() {}

    /** null khi đây không phải lỗi có mã của lượt agent. */
    static ApiException of(RestClientResponseException e) {
        Detail detail;
        try {
            var body = e.getResponseBodyAs(Body.class);
            detail = body == null ? null : body.detail();
        } catch (RestClientException | IllegalStateException unreadable) {
            // detail là chuỗi hoặc danh sách: lỗi chung của FastAPI, không phải của lượt agent.
            return null;
        }
        if (detail == null || detail.code() == null) {
            return null;
        }
        var code = CODES.getOrDefault(detail.code(), detail.code().toLowerCase());
        return new ApiException(statusOf(e, code), code, messageOf(detail));
    }

    /** Mã HTTP của ai-service đã đúng nghĩa. Riêng thiếu database là việc của người vận hành, không phải 4xx. */
    private static HttpStatus statusOf(RestClientResponseException e, String code) {
        if (code.equals("ai_unavailable")) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        var status = HttpStatus.resolve(e.getStatusCode().value());
        return status == null || !status.is4xxClientError() ? HttpStatus.CONFLICT : status;
    }

    /** Đầu vào bị từ chối thì người dùng cần biết vì sao, nên nối thêm vài lỗi đầu tiên. */
    private static String messageOf(Detail detail) {
        var message = detail.message() == null ? "Agent không nhận yêu cầu này." : detail.message();
        if (detail.problems() == null) {
            return message;
        }
        var reasons = detail.problems().stream()
                .map(Problem::text).filter(text -> text != null && !text.isBlank()).limit(MAX_PROBLEMS).toList();
        return reasons.isEmpty() ? message : message + " " + String.join(" ", reasons);
    }
}
