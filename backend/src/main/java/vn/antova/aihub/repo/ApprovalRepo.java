package vn.antova.aihub.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Approval;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface ApprovalRepo extends BaseRepo<Approval, UUID> {

    Optional<Approval> findFirstByCompanyIdAndBidIdAndDraftIdOrderByApprovedAtDescIdDesc(
            UUID companyId, UUID bidId, UUID draftId);

    Optional<Approval> findFirstByCompanyIdAndBidIdAndGateOrderByApprovedAtDescIdDesc(
            UUID companyId, UUID bidId, int gate);

    List<Approval> findTop100ByCompanyIdAndBidIdOrderByApprovedAtDescIdDesc(UUID companyId, UUID bidId);
}
