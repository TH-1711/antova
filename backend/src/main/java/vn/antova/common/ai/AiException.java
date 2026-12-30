package vn.antova.common.ai;

/** Dịch vụ AI báo lỗi có tên. Lời báo là tiếng Việt, đưa thẳng cho người dùng được. */
public class AiException extends RuntimeException {

    public AiException(String message, Throwable cause) {
        super(message, cause);
    }
}
