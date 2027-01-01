package vn.antova.company.repo;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.entity.Company;

@Transactional(propagation = Propagation.MANDATORY)
public interface CompanyRepo extends BaseRepo<Company, UUID> {

    Optional<Company> findByInviteCode(String inviteCode);

    /** SELECT ... FOR UPDATE: giữ dòng công ty tới khi transaction kết thúc. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Company c where c.id = :id")
    Optional<Company> lockById(UUID id);
}
