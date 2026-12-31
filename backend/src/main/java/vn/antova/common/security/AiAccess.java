package vn.antova.common.security;

import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.web.ApiException;

/**
 * Công ty nào được gọi AI thật. Danh sách do người vận hành đặt trong ANTOVA_AI_APPROVED_COMPANIES.
 * Chế độ là của FastAPI: AiModeJob hỏi rồi ghi vào đây, để service kiểm tra mà không phải gọi HTTP.
 */
@Component
public class AiAccess {

    private final Set<UUID> approvedCompanies;
    /** null khi chưa hỏi được FastAPI. */
    private volatile AiMode mode;

    public AiAccess(@Value("${antova.ai.approved-companies}") Set<UUID> approvedCompanies) {
        this.approvedCompanies = approvedCompanies;
    }

    public void remember(AiMode current) {
        mode = current;
    }

    public void forget() {
        mode = null;
    }

    /**
     * Ném lỗi nếu công ty không được gọi AI lúc này. Kết quả là cờ gửi kèm sang FastAPI, cũng là căn cứ tính
     * lượt: true khi được dùng AI thật, false khi chỉ được nhận dữ liệu mẫu. Đang nhớ MOCK thì công ty được duyệt
     * cũng nhận false, để FastAPI vừa đổi sang api không chạy AI thật mà không tính lượt.
     */
    public boolean check(UUID companyId) {
        var current = mode;
        if (approvedCompanies.contains(companyId)) {
            return current != AiMode.MOCK;
        }
        if (current == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai_not_ready",
                    "Chưa kết nối được dịch vụ AI. Vui lòng thử lại sau ít giây.");
        }
        if (current == AiMode.API) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ai_not_enabled",
                    "Tính năng AI chưa được bật cho công ty của bạn. Liên hệ ANTOVA để được bật.");
        }
        return false;
    }
}
