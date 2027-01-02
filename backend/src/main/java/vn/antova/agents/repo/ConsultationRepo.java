package vn.antova.agents.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.Consultation;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface ConsultationRepo extends BaseRepo<Consultation, UUID> {

    List<Consultation> findTop30ByCompanyIdAndUserIdAndDepartmentIdOrderByCreatedAtDesc(
            UUID companyId, UUID userId, UUID departmentId);
}
