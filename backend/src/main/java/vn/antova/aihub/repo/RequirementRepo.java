package vn.antova.aihub.repo;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Requirement;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface RequirementRepo extends BaseRepo<Requirement, UUID> {

    List<Requirement> findByExtractionIdInOrderByPageNumberAscNameAsc(Collection<UUID> extractionIds);

    List<Requirement> findByIdIn(Collection<UUID> ids);

    /**
     * Đọc để sửa: khóa dòng tới khi commit, để hai lần lưu cùng lúc không ghi đè nhau.
     * Yêu cầu không có company_id, nên lọc qua lần trích chứa nó.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from Requirement r
            join Extraction e on e.id = r.extractionId
            where r.id = :id and e.companyId = :companyId
            """)
    Optional<Requirement> findOwnedForUpdate(@Param("id") UUID id, @Param("companyId") UUID companyId);
}
