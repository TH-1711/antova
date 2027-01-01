package vn.antova.aihub.repo;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.IndexStatus;
import vn.antova.aihub.entity.TenderDocument;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface TenderDocumentRepo extends BaseRepo<TenderDocument, UUID> {

    Optional<TenderDocument> findByCompanyIdAndTenderId(UUID companyId, UUID tenderId);

    /**
     * Ghi kết quả lập chỉ mục cho đúng bản đã nạp lúc version. Một câu update duy nhất, nên job của bản cũ
     * về muộn không đè được bản mới, kể cả khi nội dung đang được thay cùng lúc.
     */
    @Modifying
    @Query("""
            update TenderDocument d
            set d.indexStatus = :status, d.indexFailureReason = :reason,
                d.clauseCount = :clauses, d.linkCount = :links
            where d.companyId = :companyId and d.tenderId = :tenderId and d.updatedAt = :version
            """)
    void saveIndexOutcome(
            @Param("companyId") UUID companyId,
            @Param("tenderId") UUID tenderId,
            @Param("version") Instant version,
            @Param("status") IndexStatus status,
            @Param("reason") String reason,
            @Param("clauses") Integer clauses,
            @Param("links") Integer links);
}
