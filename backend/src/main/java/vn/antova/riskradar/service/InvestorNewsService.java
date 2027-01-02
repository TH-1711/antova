package vn.antova.riskradar.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.TenderResponse;
import vn.antova.forecast.service.BidService;

/** Đọc gói thầu để tìm tin. Không gọi AI: controller gọi, sau khi transaction ở đây đã đóng. */
@Service
@Transactional(readOnly = true)
public class InvestorNewsService {

    private final BidService bidService;

    public InvestorNewsService(BidService bidService) {
        this.bidService = bidService;
    }

    /** Gói của công ty khác thì báo 404. */
    public TenderResponse tender(CurrentUser user, UUID bidId) {
        return bidService.get(user, bidId).tender();
    }
}
