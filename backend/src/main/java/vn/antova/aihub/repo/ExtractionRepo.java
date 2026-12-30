package vn.antova.aihub.repo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface ExtractionRepo extends BaseRepo<Extraction, UUID> {

    Optional<Extraction> findByIdAndCompanyId(UUID id, UUID companyId);

    List<Extraction> findTop20ByCompanyIdAndTenderIdOrderByCreatedAtDesc(UUID companyId, UUID tenderId);

    Optional<Extraction> findFirstByCompanyIdAndTenderIdAndStatusAndCreatedAtAfter(
            UUID companyId, UUID tenderId, ExtractionStatus status, Instant after);

    Optional<Extraction> findFirstByCompanyIdAndTenderIdAndStatusOrderByCreatedAtDesc(
            UUID companyId, UUID tenderId, ExtractionStatus status);

    List<Extraction> findByCompanyIdAndTenderIdAndStatusAndCreatedAtBefore(
            UUID companyId, UUID tenderId, ExtractionStatus status, Instant before);
}
