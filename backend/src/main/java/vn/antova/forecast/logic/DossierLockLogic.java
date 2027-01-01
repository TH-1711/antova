package vn.antova.forecast.logic;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.entity.DossierLock;
import vn.antova.forecast.repo.DossierLockRepo;

/**
 * Khóa hồ sơ có phiên bản, độc lập với trạng thái của gói.
 * Mọi hàm ghi nhận Bid đã được người gọi khóa dòng (BidLogic.lock), để khóa và sửa hồ sơ chạy lần lượt.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DossierLockLogic {

    /** Trùng độ dài cột unlock_reason. */
    private static final int MAX_REASON = 500;

    private final DossierLockRepo lockRepo;

    public DossierLockLogic(DossierLockRepo lockRepo) {
        this.lockRepo = lockRepo;
    }

    public DossierLock lock(Bid bid, UUID userId, String manifest) {
        if (manifest == null || manifest.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "manifest_required", "Thiếu danh sách nội dung hồ sơ.");
        }
        var last = lockRepo.findFirstByCompanyIdAndBidIdOrderByVersionDesc(bid.getCompanyId(), bid.getId());
        if (last.filter(DossierLock::isOpen).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "dossier_locked", "Hồ sơ này đang khóa rồi.");
        }
        var version = last.map(DossierLock::getVersion).orElse(0) + 1;
        return lockRepo.saveAndFlush(
                new DossierLock(bid.getCompanyId(), bid.getId(), version, userId, now(), manifest));
    }

    public DossierLock unlock(Bid bid, UUID lockId, UUID userId, String reason) {
        var text = checkReason(reason);
        var lock = lockRepo.findByIdAndCompanyIdAndBidId(lockId, bid.getCompanyId(), bid.getId())
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy lần khóa này."));
        if (!lock.isOpen()) {
            throw new ApiException(HttpStatus.CONFLICT, "lock_closed", "Lần khóa này đã được mở.");
        }
        lock.unlock(userId, now(), text);
        return lock;
    }

    /** Mới nhất trước, tối đa 100 lần. */
    public List<DossierLock> history(UUID companyId, UUID bidId) {
        return lockRepo.findTop100ByCompanyIdAndBidIdOrderByVersionDesc(companyId, bidId);
    }

    public Set<UUID> lockedAmong(UUID companyId, Collection<UUID> bidIds) {
        return new HashSet<>(lockRepo.findLockedBidIds(companyId, bidIds));
    }

    public void requireUnlocked(Bid bid) {
        if (!lockedAmong(bid.getCompanyId(), List.of(bid.getId())).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "dossier_locked",
                    "Hồ sơ đang khóa. Mở khóa rồi mới làm được việc này.");
        }
    }

    private static String checkReason(String reason) {
        var text = reason == null ? "" : reason.strip();
        if (text.isEmpty() || text.length() > MAX_REASON) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "reason_required",
                    "Ghi lý do mở khóa, tối đa 500 ký tự.");
        }
        return text;
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
