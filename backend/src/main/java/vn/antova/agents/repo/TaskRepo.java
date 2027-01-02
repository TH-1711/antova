package vn.antova.agents.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskCount;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface TaskRepo extends BaseRepo<Task, UUID> {

    List<Task> findByCompanyIdOrderByCreatedAtDesc(UUID companyId);

    Optional<Task> findByIdAndCompanyId(UUID id, UUID companyId);

    List<Task> findByCompanyIdAndBriefParentId(UUID companyId, UUID parentId);

    /** Đếm một lần cho cả trang danh sách Hub. Giữ phòng giao và phòng nhận để lọc theo quyền xem. */
    @Query("""
            select new vn.antova.agents.entity.TaskCount(t.brief.bidId, t.brief.departmentId,
                    t.brief.assignerDepartmentId, t.status, count(t))
            from Task t where t.companyId = :companyId and t.brief.bidId in :bidIds
            group by t.brief.bidId, t.brief.departmentId, t.brief.assignerDepartmentId, t.status
            """)
    List<TaskCount> countByBid(UUID companyId, Collection<UUID> bidIds);
}
