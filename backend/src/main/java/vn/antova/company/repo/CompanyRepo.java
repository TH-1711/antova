package vn.antova.company.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.entity.Company;

@Transactional(propagation = Propagation.MANDATORY)
public interface CompanyRepo extends BaseRepo<Company, UUID> {

    Optional<Company> findByInviteCode(String inviteCode);
}
