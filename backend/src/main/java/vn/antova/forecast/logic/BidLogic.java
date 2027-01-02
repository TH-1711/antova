package vn.antova.forecast.logic;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.entity.BidStatus;
import vn.antova.forecast.repo.BidRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class BidLogic {

    private final BidRepo bidRepo;
    private final DossierLockLogic lockLogic;

    public BidLogic(BidRepo bidRepo, DossierLockLogic lockLogic) {
        this.bidRepo = bidRepo;
        this.lockLogic = lockLogic;
    }

    /** status để trống là lấy mọi trạng thái. */
    public Page<Bid> list(UUID companyId, String status, int page, int perPage) {
        var statuses = status.isEmpty() ? List.of(BidStatus.values()) : List.of(parse(status));
        return bidRepo.search(companyId, statuses, PageRequest.of(page - 1, perPage));
    }

    /** Mọi gói đã tham gia, tức là không còn ở mức Đã lưu. */
    public Page<Bid> listJoined(UUID companyId, int page, int perPage) {
        var statuses = Arrays.stream(BidStatus.values()).filter(s -> s != BidStatus.SAVED).toList();
        return bidRepo.search(companyId, statuses, PageRequest.of(page - 1, perPage));
    }

    public Optional<Bid> findByTender(UUID companyId, UUID tenderId) {
        return bidRepo.findByCompanyIdAndTenderId(companyId, tenderId);
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
    public List<Bid> lost(UUID companyId) {
        return bidRepo.findByCompanyIdAndStatus(companyId, BidStatus.LOST);
    }

    public Bid get(UUID companyId, UUID id) {
        return bidRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy gói đang dự thầu."));
    }

    /** Như get, nhưng giữ khóa dòng tới hết transaction, để hai lần ghi vào một hồ sơ chạy lần lượt. */
    public Bid lock(UUID companyId, UUID id) {
        return bidRepo.lockByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy gói đang dự thầu."));
    }

    public Bid create(UUID companyId, UUID tenderId) {
        try {
            return bidRepo.saveAndFlush(new Bid(companyId, tenderId, Instant.now()));
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "bid_exists", "Gói này đã có trong Quản lý dự thầu.");
        }
    }

    public Bid move(UUID companyId, UUID id, String status) {
        var bid = lock(companyId, id);
        var next = parse(status);
        if (!bid.getStatus().next().contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT, "bad_transition",
                    "Trạng thái của gói đã thay đổi. Tải lại trang rồi thử lại.");
        }
        bid.moveTo(next, Instant.now());
        return bid;
    }

    /** Khóa dòng bid trước, để việc xóa không chen giữa lúc hồ sơ đang được nộp hay khóa. */
    public Bid delete(UUID companyId, UUID id) {
        var bid = lock(companyId, id);
        lockLogic.requireUnlocked(bid);
        if (bid.getStatus().locksDossier()) {
            throw new ApiException(HttpStatus.CONFLICT, "dossier_locked",
                    "Gói đã nộp hồ sơ nên không xóa được. Chuyển gói về đang soạn rồi mới xóa.");
        }
        bidRepo.delete(bid);
        return bid;
    }

    /** Chỉ gói chưa tham gia mới chọn NO GO được. Khóa dòng để việc tham gia không chen vào giữa. */
    public void requireNotJoined(UUID companyId, UUID tenderId) {
        var joined = bidRepo.lockByCompanyIdAndTenderId(companyId, tenderId)
                .filter(bid -> bid.getStatus() != BidStatus.SAVED);
        if (joined.isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "bid_joined",
                    "Gói này đang dự thầu. Chuyển gói về Đã lưu rồi mới chọn NO GO.");
        }
    }

    private static BidStatus parse(String status) {
        try {
            return BidStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_status", "Trạng thái không hợp lệ.");
        }
    }
}
