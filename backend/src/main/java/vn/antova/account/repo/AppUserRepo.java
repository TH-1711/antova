package vn.antova.account.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.entity.AppUser;
import vn.antova.account.entity.Role;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface AppUserRepo extends BaseRepo<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    List<AppUser> findByCompanyIdOrderByFullName(UUID companyId);

    Optional<AppUser> findByIdAndCompanyId(UUID id, UUID companyId);

    List<AppUser> findByCompanyIdAndDepartmentIdAndRole(UUID companyId, UUID departmentId, Role role);
}
