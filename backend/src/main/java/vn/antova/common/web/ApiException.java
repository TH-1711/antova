package vn.antova.common.web;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ có mã ổn định để frontend xử lý. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "not_found", message);
    }

    /** Dùng chung cho giới hạn của Spring và giới hạn kiểm trong logic. */
    public static ApiException fileTooLarge() {
        return new ApiException(HttpStatus.CONTENT_TOO_LARGE, "file_too_large", "File tối đa 10 MB.");
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
