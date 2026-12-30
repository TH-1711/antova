package vn.antova.aihub.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.BidContext;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.service.CapabilityService;
import vn.antova.forecast.service.BidService;

/** Gom dữ liệu của một gói đang dự thầu để gửi cho AI. Gói của công ty khác thì báo 404. */
@Service
@Transactional(readOnly = true)
public class BidContextService {

    private final BidService bidService;
    private final ExtractionService extractionService;
    private final CapabilityService capabilityService;

    public BidContextService(
            BidService bidService, ExtractionService extractionService, CapabilityService capabilityService) {
        this.bidService = bidService;
        this.extractionService = extractionService;
        this.capabilityService = capabilityService;
    }

    public BidContext get(CurrentUser user, UUID bidId) {
        var tender = bidService.get(user, bidId).tender();
        return new BidContext(
                tender,
                extractionService.latestRequirements(user, tender.id()),
                capabilityService.listAll(user));
    }
}
