package vn.antova.riskradar.repo;

import jakarta.persistence.LockModeType;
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
import vn.antova.riskradar.entity.CheckTemplate;
import vn.antova.riskradar.entity.TemplateStatus;

@Transactional(propagation = Propagation.MANDATORY)
public interface CheckTemplateRepo extends BaseRepo<CheckTemplate, UUID> {

    Page<CheckTemplate> findByCompanyId(UUID companyId, Pageable pageable);

    Page<CheckTemplate> findByCompanyIdAndStatus(UUID companyId, TemplateStatus status, Pageable pageable);

    /** Khóa dòng, để sửa và duyệt cùng lúc không ghi đè nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from CheckTemplate t where t.id = :id and t.companyId = :companyId")
    Optional<CheckTemplate> findOwnedForUpdate(UUID id, UUID companyId);

    /** Theo thứ tự duyệt. */
    List<CheckTemplate> findByCompanyIdAndCategoryAndStatusOrderByDecidedAtAscIdAsc(
            UUID companyId, String category, TemplateStatus status);
}
