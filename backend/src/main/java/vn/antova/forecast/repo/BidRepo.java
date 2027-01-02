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

    Optional<Bid> findByCompanyIdAndTenderId(UUID companyId, UUID tenderId);

    List<Bid> findByCompanyIdAndStatus(UUID companyId, BidStatus status);

    Page<Bid> findByCompanyIdAndStatusInOrderByUpdatedAtDescIdDesc(
            UUID companyId, Collection<BidStatus> statuses, Pageable pageable);
}
