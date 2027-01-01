package vn.antova.forecast.logic;

import java.time.Instant;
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

    public BidLogic(BidRepo bidRepo) {
        this.bidRepo = bidRepo;
    }

    /** status để trống là lấy mọi trạng thái. */
    public Page<Bid> list(UUID companyId, String status, int page, int perPage) {
        var statuses = status.isEmpty() ? List.of(BidStatus.values()) : List.of(parse(status));
        return bidRepo.findByCompanyIdAndStatusInOrderByUpdatedAtDescIdDesc(
                companyId, statuses, PageRequest.of(page - 1, perPage));
    }

    public Optional<Bid> findByTender(UUID companyId, UUID tenderId) {
        return bidRepo.findByCompanyIdAndTenderId(companyId, tenderId);
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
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
        var bid = get(companyId, id);
        var next = parse(status);
        if (!bid.getStatus().next().contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT, "bad_transition",
                    "Trạng thái của gói đã thay đổi. Tải lại trang rồi thử lại.");
        }
        bid.moveTo(next, Instant.now());
        return bid;
    }

    public void delete(UUID companyId, UUID id) {
        bidRepo.delete(get(companyId, id));
    }

    private static BidStatus parse(String status) {
        try {
            return BidStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_status", "Trạng thái không hợp lệ.");
        }
    }
}
