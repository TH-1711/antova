package vn.antova.account.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.entity.AppUser;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface AppUserRepo extends BaseRepo<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByIdAndTokenVersion(UUID id, int tokenVersion);

    /** Tăng ngay trong database: hai lần đăng xuất cùng lúc không được đưa số về lại giá trị đã dùng. */
    @Modifying
    @Query("update AppUser u set u.tokenVersion = u.tokenVersion + 1 where u.id = :id")
    void increaseTokenVersion(UUID id);
}
