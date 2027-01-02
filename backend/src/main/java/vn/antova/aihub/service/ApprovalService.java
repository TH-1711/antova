package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ApprovalRequest;
import vn.antova.aihub.dto.ApprovalResponse;
import vn.antova.aihub.entity.Approval;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftReview;
import vn.antova.aihub.logic.ApprovalLogic;
import vn.antova.aihub.logic.DraftLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.text.Hashes;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.DossierLockService;

/** Duyệt cổng 2, 3 và 4. Tài liệu đổi thì mã băm không còn khớp, lần duyệt tự hết hiệu lực. */
@Service
@Transactional
public class ApprovalService {

    private final ApprovalLogic approvalLogic;
    private final DraftLogic draftLogic;
    private final ManifestService manifestService;
    private final BidService bidService;
    private final DossierLockService lockService;

    public ApprovalService(
            ApprovalLogic approvalLogic,
            DraftLogic draftLogic,
            ManifestService manifestService,
            BidService bidService,
            DossierLockService lockService) {
        this.approvalLogic = approvalLogic;
        this.draftLogic = draftLogic;
        this.manifestService = manifestService;
        this.bidService = bidService;
        this.lockService = lockService;
    }

    @Transactional(readOnly = true)
    public List<ApprovalResponse> list(CurrentUser user, UUID bidId) {
        bidService.get(user, bidId);
        var planHash = manifestService.planHash(user, bidId);
        var dossierHash = manifestService.manifestIfReady(user, bidId).map(Hashes::sha256).orElse("");
        var latestPlan = latestId(user, bidId, Approval.PLAN_GATE);
        var latestDossier = latestId(user, bidId, Approval.DOSSIER_GATE);
        return approvalLogic.history(user.companyId(), bidId).stream()
                .map(a -> toResponse(a, switch (a.getGate()) {
                    case Approval.PLAN_GATE -> a.getId().equals(latestPlan) && a.getContentHash().equals(planHash);
                    case Approval.DOSSIER_GATE ->
                        a.getId().equals(latestDossier) && a.getContentHash().equals(dossierHash);
                    default -> isDraftApprovalValid(user, a);
                }))
                .toList();
    }

    public ApprovalResponse approve(CurrentUser user, ApprovalRequest request) {
        lockService.requireUnlocked(user, request.bidId());
        if (request.gate() == Approval.PLAN_GATE) {
            return approveWhole(user, request, manifestService.planHash(user, request.bidId()));
        }
        if (request.gate() == Approval.DOSSIER_GATE) {
            return approveWhole(user, request, Hashes.sha256(manifestService.manifest(user, request.bidId())));
        }
        var draftId = requireDraft(user, request);
        var draft = draftLogic.review(user.companyId(), draftId, true, "");
        return toResponse(recordDraft(user, draft), true);
    }

    /** Gọi sau khi bản nháp được đánh dấu đã duyệt. */
    public Approval recordDraft(CurrentUser user, Draft draft) {
        var hash = manifestService.draftHash(user, draft);
        return approvalLogic.record(
                user.companyId(), draft.getBidId(), Approval.DRAFT_GATE, draft.getId(), hash, user.userId());
    }

    /** Cổng 2 và 4 duyệt cả hồ sơ, không gắn với bản nháp nào. */
    private ApprovalResponse approveWhole(CurrentUser user, ApprovalRequest request, String hash) {
        var approval = approvalLogic.record(
                user.companyId(), request.bidId(), request.gate(), null, hash, user.userId());
        return toResponse(approval, true);
    }

    private UUID latestId(CurrentUser user, UUID bidId, int gate) {
        return approvalLogic.latestOfGate(user.companyId(), bidId, gate).map(Approval::getId).orElse(null);
    }

    private UUID requireDraft(CurrentUser user, ApprovalRequest request) {
        if (request.draftId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "draft_required", "Cổng 3 duyệt từng bản nháp.");
        }
        if (!draftLogic.get(user.companyId(), request.draftId()).getBidId().equals(request.bidId())) {
            throw ApiException.notFound("Không tìm thấy bản nháp của hồ sơ này.");
        }
        return request.draftId();
    }

    /** Còn hiệu lực khi là lần duyệt mới nhất của bản nháp mới nhất trong mục (hoặc loại), và mã băm còn khớp. */
    private boolean isDraftApprovalValid(CurrentUser user, Approval approval) {
        var companyId = user.companyId();
        var draft = draftLogic.get(companyId, approval.getDraftId());
        // Gói dùng danh mục thì nhiều mục cùng loại, nên so trong đúng mục của bản nháp.
        var newest = draft.getDossierItemId() == null
                ? draftLogic.latestDone(companyId, draft.getBidId(), draft.getKind())
                : draftLogic.latestOfItem(companyId, draft.getBidId(), draft.getDossierItemId());
        return draft.getReview() == DraftReview.APPROVED
                && newest
                        .filter(latest -> latest.getId().equals(draft.getId()))
                        .isPresent()
                && approvalLogic.latestOfDraft(companyId, draft.getBidId(), draft.getId())
                        .filter(latest -> latest.getId().equals(approval.getId()))
                        .isPresent()
                && manifestService.draftHash(user, draft).equals(approval.getContentHash());
    }

    private static ApprovalResponse toResponse(Approval a, boolean valid) {
        return new ApprovalResponse(
                a.getId(), a.getBidId(), a.getGate(), a.getDraftId(), a.getApprovedBy(), a.getApprovedAt(), valid);
    }
}
