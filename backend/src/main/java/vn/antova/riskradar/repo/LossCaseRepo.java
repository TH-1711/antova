package vn.antova.riskradar.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.riskradar.dto.LossCaseCount;
import vn.antova.riskradar.entity.LossCase;

@Transactional(propagation = Propagation.MANDATORY)
public interface LossCaseRepo extends BaseRepo<LossCase, UUID> {

    /** Ca của công ty và ca dùng chung. Ca cùng lĩnh vực với category đứng trước. */
    @Query("""
            select c from LossCase c
            where c.companyId = :companyId or c.companyId is null
            order by case when c.category = :category then 0 else 1 end, c.createdAt desc, c.id
            """)
    Page<LossCase> findVisible(UUID companyId, String category, Pageable pageable);

    @Query("""
            select new vn.antova.riskradar.dto.LossCaseCount(c.category, count(c)) from LossCase c
            where c.companyId = :companyId or c.companyId is null
            group by c.category
            """)
    List<LossCaseCount> countByCategory(UUID companyId);

    @Query("""
            select c from LossCase c
            where c.id in :ids and (c.companyId = :companyId or c.companyId is null)
            """)
    List<LossCase> findVisibleByIds(UUID companyId, Collection<UUID> ids);

    Optional<LossCase> findByIdAndCompanyId(UUID id, UUID companyId);
}
