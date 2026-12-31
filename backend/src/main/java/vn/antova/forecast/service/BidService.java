package vn.antova.forecast.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.BidResponse;
import vn.antova.forecast.dto.TenderResponse;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.logic.BidLogic;

@Service
@Transactional
public class BidService {

    private final BidLogic bidLogic;
    private final TenderService tenderService;

    public BidService(BidLogic bidLogic, TenderService tenderService) {
        this.bidLogic = bidLogic;
        this.tenderService = tenderService;
    }

    @Transactional(readOnly = true)
    public Page<BidResponse> list(CurrentUser user, String status, int page, int perPage) {
        var bids = bidLogic.list(user.companyId(), status, page, perPage);
        var tenders = tenderService.getAll(bids.map(Bid::getTenderId).getContent());
        return bids.map(bid -> toResponse(bid, tenders.get(bid.getTenderId())));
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

    @Transactional(readOnly = true)
    public BidResponse get(CurrentUser user, UUID id) {
        return toResponse(bidLogic.get(user.companyId(), id));
    }

    public BidResponse create(CurrentUser user, UUID tenderId) {
        var tender = tenderService.get(tenderId);
        return toResponse(bidLogic.create(user.companyId(), tenderId), tender);
    }

    public BidResponse move(CurrentUser user, UUID id, String status) {
        return toResponse(bidLogic.move(user.companyId(), id, status));
    }

    public void delete(CurrentUser user, UUID id) {
        bidLogic.delete(user.companyId(), id);
    }

    private BidResponse toResponse(Bid bid) {
        return toResponse(bid, tenderService.get(bid.getTenderId()));
    }

    private static BidResponse toResponse(Bid bid, TenderResponse tender) {
        var next = bid.getStatus().next().stream().map(Enum::name).toList();
        return new BidResponse(bid.getId(), tender, bid.getStatus().name(), next,
                bid.getStatus().locksDossier(), bid.getUpdatedAt());
    }
}
