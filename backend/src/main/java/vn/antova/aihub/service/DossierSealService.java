package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.DossierSealResponse;
import vn.antova.aihub.entity.Approval;
import vn.antova.aihub.logic.ApprovalLogic;
import vn.antova.aihub.logic.DossierScoreLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.text.Hashes;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.dto.DossierLockResponse;
import vn.antova.forecast.service.DossierLockService;

/** Khóa hồ sơ đã qua cổng 4. Module forecast giữ khóa, ở đây quyết định có được khóa không. */
@Service
@Transactional
public class DossierSealService {

    private final ApprovalLogic approvalLogic;
    private final DossierScoreLogic scoreLogic;
    private final ManifestService manifestService;
    private final DossierLockService lockService;

    public DossierSealService(
            ApprovalLogic approvalLogic,
            DossierScoreLogic scoreLogic,
            ManifestService manifestService,
            DossierLockService lockService) {
        this.approvalLogic = approvalLogic;
        this.scoreLogic = scoreLogic;
        this.manifestService = manifestService;
        this.lockService = lockService;
    }

    public DossierSealResponse lock(CurrentUser user, UUID bidId) {
        lockService.requireUnlocked(user, bidId);
        var manifest = manifestService.manifest(user, bidId);
        var hash = Hashes.sha256(manifest);
        approvalLogic.latestOfGate(user.companyId(), bidId, Approval.DOSSIER_GATE)
                .filter(a -> a.getContentHash().equals(hash))
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "approval_required",
                        "Hồ sơ chưa được duyệt cuối, hoặc đã đổi sau khi duyệt. Duyệt cả bộ rồi mới khóa."));
        return new DossierSealResponse(lockService.lock(user, bidId, manifest), warnings(user, bidId));
    }

    public DossierLockResponse unlock(CurrentUser user, UUID bidId, UUID lockId, String reason) {
        return lockService.unlock(user, bidId, lockId, reason);
    }

    @Transactional(readOnly = true)
    public List<DossierLockResponse> history(CurrentUser user, UUID bidId) {
        return lockService.history(user, bidId);
    }

    private List<String> warnings(CurrentUser user, UUID bidId) {
        if (!scoreLogic.isScored(user.companyId(), bidId)) {
            return List.of("Hồ sơ chưa được chấm.");
        }
        var conclusion = scoreLogic.get(user.companyId(), bidId).getConclusion();
        return "chua_nop_duoc".equals(conclusion)
                ? List.of("Kết quả chấm gần nhất là chưa nộp được.")
                : List.of();
    }
}
