package vn.antova.common.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Truy vấn chung của các bảng kế thừa BidRun. */
@NoRepositoryBean
@Transactional(propagation = Propagation.MANDATORY)
public interface BidRunRepo<T extends BidRun> extends BaseRepo<T, UUID> {

    Optional<T> findByIdAndCompanyId(UUID id, UUID companyId);

    List<T> findTop20ByCompanyIdAndBidIdOrderByCreatedAtDescIdDesc(UUID companyId, UUID bidId);

    Optional<T> findFirstByCompanyIdAndBidIdAndStatusAndCreatedAtAfter(
            UUID companyId, UUID bidId, RunStatus status, Instant after);

    List<T> findByCompanyIdAndBidIdAndStatusAndCreatedAtBefore(
            UUID companyId, UUID bidId, RunStatus status, Instant before);
}
