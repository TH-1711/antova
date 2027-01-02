package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.ReasonReadingRequested;
import vn.antova.forecast.dto.ReasonTender;
import vn.antova.forecast.dto.TenderDecisionResponse;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.entity.TenderDecision;
import vn.antova.forecast.logic.BidLogic;
import vn.antova.forecast.logic.DecisionSignalLogic;
import vn.antova.forecast.logic.TenderDecisionLogic;
import vn.antova.forecast.logic.TenderLogic;

@Service
@Transactional
public class TenderDecisionService {

    private final TenderDecisionLogic decisionLogic;
    private final TenderLogic tenderLogic;
    private final BidLogic bidLogic;
    private final DecisionSignalLogic signalLogic;
    private final ApplicationEventPublisher events;

    public TenderDecisionService(
            TenderDecisionLogic decisionLogic,
            TenderLogic tenderLogic,
            BidLogic bidLogic,
            DecisionSignalLogic signalLogic,
            ApplicationEventPublisher events) {
        this.decisionLogic = decisionLogic;
        this.tenderLogic = tenderLogic;
        this.bidLogic = bidLogic;
        this.signalLogic = signalLogic;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<TenderDecisionResponse> history(CurrentUser user, UUID tenderId) {
        var tender = tenderLogic.get(tenderId);
        return decisionLogic.history(user.companyId(), tender.getId()).stream()
                .map(TenderDecisionService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<TenderDecisionResponse> declined(CurrentUser user, int page, int perPage) {
        return decisionLogic.declined(user.companyId(), page, perPage).map(TenderDecisionService::toResponse);
    }

    /** Gói đang chờ quyết định thì ẩn đi, hồ sơ của nó không mất. AI đọc lý do sau khi đã lưu. */
    public TenderDecisionResponse decline(CurrentUser user, UUID tenderId, String reason) {
        var tender = tenderLogic.get(tenderId);
        bidLogic.requireNotJoined(user.companyId(), tender.getId());
        var existing = decisionLogic.alreadyDeclined(user.companyId(), tender.getId(), reason);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }
        var decision = decisionLogic.decline(user, tender.getId(), reason);
        if (decision.getReason() != null) {
            requestReading(decision, tender);
        }
        return toResponse(decision);
    }

    /** Chỉ bỏ NO GO. Bỏ GO là lùi hoặc xóa gói trong Quản lý dự thầu. */
    public void undoDecline(CurrentUser user, UUID tenderId) {
        decisionLogic.undoDecline(user, tenderLogic.get(tenderId).getId());
    }

    private void requestReading(TenderDecision decision, Tender t) {
        var facts = new ReasonTender(t.getName(), t.getInvestor(), t.getCategory(), t.getProvince());
        events.publishEvent(new ReasonReadingRequested(
                signalLogic.start(decision).getId(), decision.getReason(), facts));
    }

    private static TenderDecisionResponse toResponse(TenderDecision d) {
        return new TenderDecisionResponse(
                d.getId(), d.getTenderId(), d.getChoice().name(), d.getReason(), d.getCreatedAt());
    }
}
