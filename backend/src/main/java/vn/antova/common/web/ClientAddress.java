package vn.antova.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Địa chỉ mạng của người gọi. Sau Vercel, địa chỉ kết nối là của proxy, còn địa chỉ thật nằm trong header do
 * Vercel ghi. Chạy nơi khác thì ai cũng tự đặt được header đó, nên chỉ đọc khi cấu hình bật.
 */
@Component
public class ClientAddress {

    static final String VERCEL_HEADER = "x-vercel-forwarded-for";

    private final boolean behindVercel;

    public ClientAddress(@Value("${antova.behind-vercel}") boolean behindVercel) {
        this.behindVercel = behindVercel;
    }

    public String of(HttpServletRequest request) {
        var forwarded = behindVercel ? request.getHeader(VERCEL_HEADER) : null;
        return forwarded == null || forwarded.isBlank()
                ? request.getRemoteAddr()
                : forwarded.split(",", 2)[0].strip();
    }
}
