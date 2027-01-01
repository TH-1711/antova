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

    /** draftId chỉ có ở cổng 3. */
    public Approval record(UUID companyId, UUID bidId, int gate, UUID draftId, String contentHash, UUID userId) {
        var now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        return approvalRepo.save(new Approval(companyId, bidId, gate, draftId, contentHash, userId, now));
    }

    public Optional<Approval> latestOfDraft(UUID companyId, UUID bidId, UUID draftId) {
        return approvalRepo.findFirstByCompanyIdAndBidIdAndDraftIdOrderByApprovedAtDescIdDesc(
                companyId, bidId, draftId);
    }

    /** Dùng cho cổng 2 và 4, mỗi hồ sơ một lần duyệt còn tính. */
    public Optional<Approval> latestOfGate(UUID companyId, UUID bidId, int gate) {
        return approvalRepo.findFirstByCompanyIdAndBidIdAndGateOrderByApprovedAtDescIdDesc(companyId, bidId, gate);
    }

    /** Mới nhất trước, tối đa 100 lần. */
    public List<Approval> history(UUID companyId, UUID bidId) {
        return approvalRepo.findTop100ByCompanyIdAndBidIdOrderByApprovedAtDescIdDesc(companyId, bidId);
    }
}
