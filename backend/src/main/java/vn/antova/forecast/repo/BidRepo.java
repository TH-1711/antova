package vn.antova.forecast.repo;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.entity.BidStatus;

@Transactional(propagation = Propagation.MANDATORY)
public interface BidRepo extends BaseRepo<Bid, UUID> {

    Optional<Bid> findByIdAndCompanyId(UUID id, UUID companyId);

    Optional<Bid> findByCompanyIdAndTenderId(UUID companyId, UUID tenderId);

    Page<Bid> findByCompanyIdAndStatusInOrderByUpdatedAtDescIdDesc(
            UUID companyId, Collection<BidStatus> statuses, Pageable pageable);
}
