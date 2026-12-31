package vn.antova.riskradar.service;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.service.AiQuotaService;
import vn.antova.aihub.service.BidContextService;
import vn.antova.aihub.service.DraftService;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.AiAccess;
import vn.antova.common.security.CurrentUser;
import vn.antova.riskradar.dto.DraftText;
import vn.antova.riskradar.dto.RiskScanRequested;
import vn.antova.riskradar.dto.RiskScanResponse;
import vn.antova.riskradar.dto.WarningData;
import vn.antova.riskradar.dto.WarningResponse;
import vn.antova.riskradar.entity.RiskScan;
import vn.antova.riskradar.entity.RiskWarning;
import vn.antova.riskradar.logic.RiskScanLogic;

@Service
@Transactional
public class RiskScanService {

    private final RiskScanLogic riskScanLogic;
    private final LossCaseService lossCaseService;
    private final BidContextService bidContextService;
    private final DraftService draftService;
    private final AiAccess aiAccess;
    private final AiQuotaService aiQuotaService;
    private final ApplicationEventPublisher events;

    public RiskScanService(
            RiskScanLogic riskScanLogic,
            LossCaseService lossCaseService,
            BidContextService bidContextService,
            DraftService draftService,
            AiAccess aiAccess,
            AiQuotaService aiQuotaService,
            ApplicationEventPublisher events) {
        this.riskScanLogic = riskScanLogic;
        this.lossCaseService = lossCaseService;
        this.bidContextService = bidContextService;
        this.draftService = draftService;
        this.aiAccess = aiAccess;
        this.aiQuotaService = aiQuotaService;
        this.events = events;
    }

    public RiskScanResponse request(CurrentUser user, UUID bidId) {
        var context = bidContextService.get(user, bidId);
        var realAiAllowed = aiAccess.check(user.companyId());
        var running = riskScanLogic.findRunning(user.companyId(), bidId);
        if (running.isPresent()) {
            return toResponse(running.get());
        }
        var lossCases = lossCaseService.relevant(user, context.tender().category());
        var scan = riskScanLogic.start(
                user.companyId(), bidId, !context.requirements().isEmpty(), !lossCases.isEmpty());
        aiQuotaService.takeOne(user.companyId(), realAiAllowed);
        events.publishEvent(new RiskScanRequested(
                scan.getId(), user.companyId(), context, latestDrafts(user, bidId), lossCases, realAiAllowed));
        return toResponse(scan);
    }

    @Transactional(readOnly = true)
    public RiskScanResponse get(CurrentUser user, UUID id) {
        return toResponse(riskScanLogic.get(user.companyId(), id));
    }

    @Transactional(readOnly = true)
    public List<RiskScanResponse> list(CurrentUser user, UUID bidId) {
        return toResponses(riskScanLogic.list(user.companyId(), bidId));
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(UUID id, AiMode mode, List<WarningData> items) {
        riskScanLogic.complete(id, mode, items);
    }

    /** Job gọi khi AI lỗi. reason trống khi không có lời giải thích cho người dùng. */
    public void fail(UUID id, String reason) {
        riskScanLogic.fail(id, reason);
    }

    /** Bản mới nhất của từng mục. Danh sách đã xếp mới nhất ở trên. */
    private List<DraftText> latestDrafts(CurrentUser user, UUID bidId) {
        var seen = new HashSet<String>();
        return draftService.list(user, bidId).stream()
                .filter(d -> d.content() != null && seen.add(d.kind()))
                .map(d -> new DraftText(d.kind(), d.content()))
                .toList();
    }

    private RiskScanResponse toResponse(RiskScan scan) {
        return toResponses(List.of(scan)).getFirst();
    }

    private List<RiskScanResponse> toResponses(List<RiskScan> scans) {
        var warnings = riskScanLogic.warningsOf(scans.stream().map(RiskScan::getId).toList());
        return scans.stream().map(s -> toResponse(s, warnings.getOrDefault(s.getId(), List.of()))).toList();
    }

    private static RiskScanResponse toResponse(RiskScan s, List<RiskWarning> warnings) {
        return new RiskScanResponse(
                s.getId(), s.getBidId(), s.getStatus().name(),
                s.getAiMode() == null ? null : s.getAiMode().name(), s.getFailureReason(),
                warnings.stream().map(RiskScanService::toResponse).toList(), s.getCreatedAt());
    }

    private static WarningResponse toResponse(RiskWarning w) {
        return new WarningResponse(
                w.getId(), w.getTitle(), w.getDetail(), w.getSeverity().name(), w.getLossCaseTitle(),
                w.getPageNumber(), w.getQuote());
    }
}
