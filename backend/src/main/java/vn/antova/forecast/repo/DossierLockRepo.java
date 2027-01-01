package vn.antova.forecast.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.DossierLock;

@Transactional(propagation = Propagation.MANDATORY)
public interface DossierLockRepo extends BaseRepo<DossierLock, UUID> {

    Optional<DossierLock> findByIdAndCompanyIdAndBidId(UUID id, UUID companyId, UUID bidId);

    Optional<DossierLock> findFirstByCompanyIdAndBidIdOrderByVersionDesc(UUID companyId, UUID bidId);

    List<DossierLock> findTop100ByCompanyIdAndBidIdOrderByVersionDesc(UUID companyId, UUID bidId);

    /** Trong các gói đã cho, gói nào đang khóa. Một câu cho cả danh sách. */
    @Query("""
            select l.bidId from DossierLock l
            where l.companyId = :companyId and l.bidId in :bidIds and l.openMarker = true
            """)
    List<UUID> findLockedBidIds(UUID companyId, Collection<UUID> bidIds);
}
