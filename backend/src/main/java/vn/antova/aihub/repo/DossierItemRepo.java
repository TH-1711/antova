package vn.antova.aihub.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.DossierItem;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface DossierItemRepo extends BaseRepo<DossierItem, UUID> {

    List<DossierItem> findByCompanyIdAndBidIdOrderByPosition(UUID companyId, UUID bidId);

    Optional<DossierItem> findByIdAndCompanyIdAndBidId(UUID id, UUID companyId, UUID bidId);
}
