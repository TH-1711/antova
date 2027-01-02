package vn.antova.forecast.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.BidResponse;
import vn.antova.forecast.dto.TenderResponse;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.logic.BidLogic;
import vn.antova.forecast.logic.DossierLockLogic;
import vn.antova.forecast.logic.TenderDecisionLogic;

@Service
@Transactional
public class BidService {

    private final BidLogic bidLogic;
    private final TenderService tenderService;
    private final DossierLockLogic lockLogic;
    private final TenderDecisionLogic decisionLogic;

    public BidService(
            BidLogic bidLogic, TenderService tenderService, DossierLockLogic lockLogic,
            TenderDecisionLogic decisionLogic) {
        this.bidLogic = bidLogic;
        this.tenderService = tenderService;
        this.lockLogic = lockLogic;
        this.decisionLogic = decisionLogic;
    }

    @Transactional(readOnly = true)
    public Page<BidResponse> list(CurrentUser user, String status, int page, int perPage) {
        return toResponses(user, bidLogic.list(user.companyId(), status, page, perPage));
    }

    private Page<BidResponse> toResponses(CurrentUser user, Page<Bid> bids) {
        var tenders = tenderService.getAll(bids.map(Bid::getTenderId).getContent());
        var locked = lockLogic.lockedAmong(user.companyId(), bids.map(Bid::getId).getContent());
        return bids.map(bid -> toResponse(bid, tenders.get(bid.getTenderId()), locked.contains(bid.getId())));
    }

    @Transactional(readOnly = true)
    public Page<BidResponse> listJoined(CurrentUser user, int page, int perPage) {
        return toResponses(user, bidLogic.listJoined(user.companyId(), page, perPage));
    }

    /** Danh sách rỗng khi công ty chưa theo gói này. */
    @Transactional(readOnly = true)
    public List<BidResponse> listByTender(CurrentUser user, UUID tenderId) {
        return bidLogic.findByTender(user.companyId(), tenderId).map(this::toResponse).stream().toList();
    }

    /** Như listByTender, nhưng khóa dòng bid tới hết transaction của người gọi. */
    public Optional<BidResponse> lockByTender(CurrentUser user, UUID tenderId) {
        return bidLogic.findByTender(user.companyId(), tenderId)
                .map(bid -> toResponse(bidLogic.lock(user.companyId(), bid.getId())));
    }

    /** Các gói công ty đang ghi là trượt: mã gói dự thầu và mã gói thầu của nó. */
    @Transactional(readOnly = true)
    public Map<UUID, UUID> lostBids(CurrentUser user) {
        return bidLogic.lost(user.companyId()).stream().collect(Collectors.toMap(Bid::getId, Bid::getTenderId));
    }

    @Transactional(readOnly = true)
    public BidResponse get(CurrentUser user, UUID id) {
        return toResponse(bidLogic.get(user.companyId(), id));
    }

    public BidResponse create(CurrentUser user, UUID tenderId) {
        var tender = tenderService.get(tenderId);
        var bid = bidLogic.create(user.companyId(), tenderId);
        decisionLogic.follow(user, bid);
        return toResponse(bid, tender, false);
    }

    public BidResponse move(CurrentUser user, UUID id, String status) {
        var bid = bidLogic.move(user.companyId(), id, status);
        decisionLogic.follow(user, bid);
        return toResponse(bid);
    }

    public void delete(CurrentUser user, UUID id) {
        var bid = bidLogic.delete(user.companyId(), id);
        decisionLogic.clear(user, bid.getTenderId());
    }

    private BidResponse toResponse(Bid bid) {
        var locked = !lockLogic.lockedAmong(bid.getCompanyId(), List.of(bid.getId())).isEmpty();
        return toResponse(bid, tenderService.get(bid.getTenderId()), locked);
    }

    /** dossierLocked đúng khi đã nộp hoặc đang có khóa hồ sơ. */
    private static BidResponse toResponse(Bid bid, TenderResponse tender, boolean locked) {
        var next = bid.getStatus().next().stream().map(Enum::name).toList();
        var reason = lockReason(bid, locked);
        return new BidResponse(bid.getId(), tender, bid.getStatus().name(), next,
                reason != null, reason, bid.getUpdatedAt());
    }

    /** Bản khóa được ưu tiên, vì đổi trạng thái không mở được nó. */
    private static String lockReason(Bid bid, boolean locked) {
        if (locked) {
            return "LOCKED";
        }
        return bid.getStatus().locksDossier() ? "SUBMITTED" : null;
    }
}
