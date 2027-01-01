package vn.antova.agents.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.Task;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface TaskRepo extends BaseRepo<Task, UUID> {

    List<Task> findByCompanyIdOrderByCreatedAtDesc(UUID companyId);

    Optional<Task> findByIdAndCompanyId(UUID id, UUID companyId);

    List<Task> findByCompanyIdAndBriefParentId(UUID companyId, UUID parentId);
}
