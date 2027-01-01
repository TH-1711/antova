package vn.antova.aihub.repo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.aihub.entity.ExtractionStep;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface ExtractionRepo extends BaseRepo<Extraction, UUID> {

    Optional<Extraction> findByIdAndCompanyId(UUID id, UUID companyId);

    List<Extraction> findTop20ByCompanyIdAndTenderIdOrderByCreatedAtDesc(UUID companyId, UUID tenderId);

    Optional<Extraction> findFirstByCompanyIdAndTenderIdAndStatusAndUpdatedAtAfter(
            UUID companyId, UUID tenderId, ExtractionStatus status, Instant after);

    Optional<Extraction> findFirstByCompanyIdAndTenderIdAndStatusOrderByCreatedAtDesc(
            UUID companyId, UUID tenderId, ExtractionStatus status);

    List<Extraction> findByCompanyIdAndTenderIdAndStatusAndUpdatedAtBefore(
            UUID companyId, UUID tenderId, ExtractionStatus status, Instant before);

    /** Giành lượt: chỉ đổi được khi chưa ai đổi trước. Trả 0 là việc đã thuộc về job khác hoặc đã xong. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Extraction e set e.step = :to, e.attempts = e.attempts + :added, e.updatedAt = :now
            where e.id = :id and e.status = :pending and e.step = :from and e.attempts = :attempts
            """)
    int advance(UUID id, ExtractionStatus pending, ExtractionStep from, int attempts,
            ExtractionStep to, int added, Instant now);

    /** Đưa việc bị bỏ dở về hàng chờ. Hai người cùng hỏi thì chỉ một người được 1. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Extraction e set e.step = :queued, e.updatedAt = :now
            where e.id = :id and e.status = :pending and e.updatedAt < :before
            """)
    int requeue(UUID id, ExtractionStatus pending, ExtractionStep queued, Instant before, Instant now);
}
