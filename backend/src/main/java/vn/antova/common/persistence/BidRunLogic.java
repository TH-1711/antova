package vn.antova.common.persistence;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;

/** Quy tắc chung của mọi lần chạy AI trên một gói: chống chạy trùng, bỏ lần đã chết, lọc theo công ty. */
@Transactional(propagation = Propagation.MANDATORY)
public abstract class BidRunLogic<T extends BidRun> {

    /** Quá thời gian này coi như job đã chết (ví dụ backend tắt giữa chừng), cho phép chạy lại. */
    private static final Duration STALE_AFTER = Duration.ofMinutes(5);

    private final BidRunRepo<T> repo;

    protected BidRunLogic(BidRunRepo<T> repo) {
        this.repo = repo;
    }

    public Optional<T> findRunning(UUID companyId, UUID bidId) {
        return repo.findFirstByCompanyIdAndBidIdAndStatusAndCreatedAtAfter(
                companyId, bidId, RunStatus.PENDING, Instant.now().minus(STALE_AFTER));
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
    public T get(UUID companyId, UUID id) {
        return repo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy kết quả này."));
    }

    public List<T> list(UUID companyId, UUID bidId) {
        return repo.findTop20ByCompanyIdAndBidIdOrderByCreatedAtDescIdDesc(companyId, bidId);
    }

    public void fail(UUID id, String reason) {
        findPending(id).ifPresent(run -> run.fail(reason));
    }

    /** Hai request tới cùng lúc đều qua được findRunning, nên ràng buộc trong database mới là chốt chặn cuối. */
    protected T insert(T run) {
        releaseStale(run.getCompanyId(), run.getBidId());
        try {
            return repo.saveAndFlush(run);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "ai_running",
                    "AI đang xử lý một yêu cầu khác của gói này. Chờ xong rồi thử lại.");
        }
    }

    /** Trống khi lần chạy đã xong hoặc gói đã bị xóa, để kết quả tới muộn không ghi đè. */
    protected Optional<T> findPending(UUID id) {
        return repo.findById(id).filter(run -> run.getStatus() == RunStatus.PENDING);
    }

    /** Lần chạy đã chết vẫn giữ chỗ. Phải ghi ngay, vì Hibernate chạy insert trước update. */
    private void releaseStale(UUID companyId, UUID bidId) {
        var stale = repo.findByCompanyIdAndBidIdAndStatusAndCreatedAtBefore(
                companyId, bidId, RunStatus.PENDING, Instant.now().minus(STALE_AFTER));
        for (var run : stale) {
            run.fail("Lần chạy bị gián đoạn.");
            repo.saveAndFlush(run);
        }
    }
}
