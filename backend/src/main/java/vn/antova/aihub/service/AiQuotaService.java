package vn.antova.aihub.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.logic.AiQuotaLogic;

/**
 * Mọi luồng AI gọi sau khi đã tạo lần chạy, trong cùng transaction. Nhờ vậy yêu cầu bị từ chối vì lý do khác
 * không mất lượt, và hết lượt thì lần chạy vừa tạo cũng bị hủy.
 */
@Service
@Transactional
public class AiQuotaService {

    private final AiQuotaLogic aiQuotaLogic;

    public AiQuotaService(AiQuotaLogic aiQuotaLogic) {
        this.aiQuotaLogic = aiQuotaLogic;
    }

    /** realAi là kết quả của AiAccess.check. Dữ liệu mẫu không tính lượt. */
    public void takeOne(UUID companyId, boolean realAi) {
        if (realAi) {
            aiQuotaLogic.takeOne(companyId);
        }
    }
}
