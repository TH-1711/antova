package vn.antova.forecast.repo;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.entity.BidStatus;

@Transactional(propagation = Propagation.MANDATORY)
public interface BidRepo extends BaseRepo<Bid, UUID> {

    Optional<Bid> findByIdAndCompanyId(UUID id, UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bid b where b.id = :id and b.companyId = :companyId")
    Optional<Bid> lockByIdAndCompanyId(UUID id, UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bid b where b.companyId = :companyId and b.tenderId = :tenderId")
    Optional<Bid> lockByCompanyIdAndTenderId(UUID companyId, UUID tenderId);

    Optional<Bid> findByCompanyIdAndTenderId(UUID companyId, UUID tenderId);

    List<Bid> findByCompanyIdAndStatus(UUID companyId, BidStatus status);

    /** Gói đã NO GO thì không hiện, nhưng bid và hồ sơ của nó vẫn còn: bỏ NO GO là hiện lại. */
    @Query("""
            select b from Bid b
            where b.companyId = :companyId and b.status in :statuses and not
            """ + TenderDecisionRepo.BID_DECLINED + """
            order by b.updatedAt desc, b.id desc
            """)
    Page<Bid> search(UUID companyId, Collection<BidStatus> statuses, Pageable pageable);
}
