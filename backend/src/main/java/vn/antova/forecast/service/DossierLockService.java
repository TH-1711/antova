package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.DossierLockResponse;
import vn.antova.forecast.entity.DossierLock;
import vn.antova.forecast.logic.BidLogic;
import vn.antova.forecast.logic.DossierLockLogic;

@Service
@Transactional
public class DossierLockService {

    private final BidLogic bidLogic;
    private final DossierLockLogic lockLogic;

    public DossierLockService(BidLogic bidLogic, DossierLockLogic lockLogic) {
        this.bidLogic = bidLogic;
        this.lockLogic = lockLogic;
    }

    /** manifest do người gọi lập: module này không biết hồ sơ gồm những gì ở module khác. */
    public DossierLockResponse lock(CurrentUser user, UUID bidId, String manifest) {
        var bid = bidLogic.lock(user.companyId(), bidId);
        return toResponse(lockLogic.lock(bid, user.userId(), manifest));
    }

    public DossierLockResponse unlock(CurrentUser user, UUID bidId, UUID lockId, String reason) {
        var bid = bidLogic.lock(user.companyId(), bidId);
        return toResponse(lockLogic.unlock(bid, lockId, user.userId(), reason));
    }

    @Transactional(readOnly = true)
    public List<DossierLockResponse> history(CurrentUser user, UUID bidId) {
        bidLogic.get(user.companyId(), bidId);
        return lockLogic.history(user.companyId(), bidId).stream().map(DossierLockService::toResponse).toList();
    }

    /**
     * Gọi trước khi sửa hồ sơ: đang khóa thì 409. Giữ khóa dòng bid tới hết transaction của người gọi,
     * nên không ai khóa hồ sơ chen vào giữa lúc đang sửa.
     */
    public void requireUnlocked(CurrentUser user, UUID bidId) {
        lockLogic.requireUnlocked(bidLogic.lock(user.companyId(), bidId));
    }

    /** Như requireUnlocked nhưng không ném lỗi, cho lệnh đọc có kèm việc lưu bù. */
    public boolean isUnlocked(CurrentUser user, UUID bidId) {
        var bid = bidLogic.lock(user.companyId(), bidId);
        return lockLogic.lockedAmong(user.companyId(), List.of(bid.getId())).isEmpty();
    }

    private static DossierLockResponse toResponse(DossierLock l) {
        return new DossierLockResponse(
                l.getId(), l.getBidId(), l.getVersion(), l.getLockedBy(), l.getLockedAt(), l.getManifest(),
                l.getUnlockedBy(), l.getUnlockedAt(), l.getUnlockReason());
    }
}
