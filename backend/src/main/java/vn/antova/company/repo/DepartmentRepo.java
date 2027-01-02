package vn.antova.company.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.entity.Department;

@Transactional(propagation = Propagation.MANDATORY)
public interface DepartmentRepo extends BaseRepo<Department, UUID> {

    List<Department> findByCompanyIdOrderByPositionNo(UUID companyId);

    Optional<Department> findByIdAndCompanyId(UUID id, UUID companyId);
}
