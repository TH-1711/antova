package vn.antova.agents.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.AgentConfig;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface AgentConfigRepo extends BaseRepo<AgentConfig, UUID> {

    List<AgentConfig> findByCompanyId(UUID companyId);

    Optional<AgentConfig> findByCompanyIdAndDepartmentId(UUID companyId, UUID departmentId);
}
