package vn.antova.agents.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.TaskMessage;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface TaskMessageRepo extends BaseRepo<TaskMessage, UUID> {

    List<TaskMessage> findByCompanyIdAndTaskIdOrderByCreatedAt(UUID companyId, UUID taskId);
}
