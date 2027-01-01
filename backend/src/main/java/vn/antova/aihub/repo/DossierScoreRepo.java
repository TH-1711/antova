package vn.antova.aihub.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.DossierScore;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface DossierScoreRepo extends BaseRepo<DossierScore, UUID> {

    Optional<DossierScore> findByCompanyIdAndBidId(UUID companyId, UUID bidId);

    boolean existsByCompanyIdAndBidId(UUID companyId, UUID bidId);
}
