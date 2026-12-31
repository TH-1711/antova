package vn.antova.common.ai;

import org.springframework.http.HttpStatus;
import vn.antova.common.web.ApiException;

/**
 * Dịch vụ AI báo lỗi có tên. Lời báo là tiếng Việt, đưa thẳng cho người dùng được. Là ApiException nên
 * ApiExceptionHandler trả đúng vỏ lỗi khi controller gọi AI, mà common.web không phải biết tới common.ai.
 */
public class AiException extends ApiException {

    public AiException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "ai_unavailable", message);
        initCause(cause);
    }
}
