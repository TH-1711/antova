package vn.antova.aihub.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftKind;
import vn.antova.common.persistence.BidRunRepo;
import vn.antova.common.persistence.RunStatus;

@Transactional(propagation = Propagation.MANDATORY)
public interface DraftRepo extends BidRunRepo<Draft> {

    List<Draft> findByCompanyIdAndBidIdAndDossierItemId(UUID companyId, UUID bidId, UUID dossierItemId);

    Optional<Draft> findFirstByCompanyIdAndBidIdAndDossierItemIdAndStatusOrderByCreatedAtDescIdDesc(
            UUID companyId, UUID bidId, UUID dossierItemId, RunStatus status);

    boolean existsByAgentSessionIdAndKind(UUID agentSessionId, DraftKind kind);

    Optional<Draft> findFirstByCompanyIdAndBidIdAndKindAndStatusOrderByCreatedAtDescIdDesc(
            UUID companyId, UUID bidId, DraftKind kind, RunStatus status);
}
