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

    Page<LossCase> findByCompanyIdAndBidIdOrderByCreatedAtDescIdAsc(UUID companyId, UUID bidId, Pageable pageable);

    /**
     * Ca có thể lặp lại ở một gói: cùng chỉ số, cùng nhóm yêu cầu, hoặc chưa gắn yêu cầu nào. Không có ca thua giá.
     * Gói chưa được xếp nhóm (grouped là false) thì lấy cả ca khác, vì chưa biết chúng có liên quan không.
     * Ca của công ty trước, cùng lĩnh vực trước, mới trước.
     */
    @Query("""
            select c from LossCase c
            where (c.companyId = :companyId or c.companyId is null)
                and (c.cause is null or c.cause <> vn.antova.riskradar.entity.LossCause.PRICE)
                and (:grouped = false
                    or c.requirement.metric in :metrics
                    or c.requirement.group in :groups
                    or c.requirement.group is null)
            order by
                case when c.companyId is null then 1 else 0 end,
                case when c.category = :category then 0 else 1 end,
                c.createdAt desc, c.id
            """)
    List<LossCase> findRelated(
            UUID companyId, String category, Collection<String> metrics, Collection<String> groups, boolean grouped,
            Pageable pageable);

    List<LossCase> findByCompanyIdAndBidId(UUID companyId, UUID bidId);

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
