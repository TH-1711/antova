package vn.antova.aihub.logic;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Approval;
import vn.antova.aihub.repo.ApprovalRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ApprovalLogic {

    private final ApprovalRepo approvalRepo;

    public ApprovalLogic(ApprovalRepo approvalRepo) {
        this.approvalRepo = approvalRepo;
    }

    /** draftId để trống là duyệt cả hồ sơ. */
    public Approval record(UUID companyId, UUID bidId, UUID draftId, String contentHash, UUID userId) {
        var now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        return approvalRepo.save(new Approval(companyId, bidId, draftId, contentHash, userId, now));
    }

    public Optional<Approval> latestOfDraft(UUID companyId, UUID bidId, UUID draftId) {
        return approvalRepo.findFirstByCompanyIdAndBidIdAndDraftIdOrderByApprovedAtDescIdDesc(
                companyId, bidId, draftId);
    }

    public Optional<Approval> latestOfDossier(UUID companyId, UUID bidId) {
        return approvalRepo.findFirstByCompanyIdAndBidIdAndGateOrderByApprovedAtDescIdDesc(
                companyId, bidId, Approval.DOSSIER_GATE);
    }

    /** Mới nhất trước, tối đa 100 lần. */
    public List<Approval> history(UUID companyId, UUID bidId) {
        return approvalRepo.findTop100ByCompanyIdAndBidIdOrderByApprovedAtDescIdDesc(companyId, bidId);
    }
}
