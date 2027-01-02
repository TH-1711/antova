package vn.antova.agents.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.DepartmentDocument;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface DepartmentDocumentRepo extends BaseRepo<DepartmentDocument, UUID> {

    List<DepartmentDocument> findByCompanyIdAndDepartmentIdOrderByTitleAscVersionDesc(
            UUID companyId, UUID departmentId);

    Optional<DepartmentDocument> findByIdAndCompanyId(UUID id, UUID companyId);
}
