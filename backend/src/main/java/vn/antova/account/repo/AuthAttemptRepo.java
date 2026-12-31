package vn.antova.account.repo;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.entity.AuthAttempt;
import vn.antova.common.persistence.BaseRepo;

/** Mọi lần đếm là một câu lệnh có điều kiện, để nhiều request cùng lúc không vượt được mức. */
@Transactional(propagation = Propagation.MANDATORY)
public interface AuthAttemptRepo extends BaseRepo<AuthAttempt, String> {

    /** Khoảng cũ đã hết thì đếm lại từ 0. */
    @Modifying
    @Query("update AuthAttempt a set a.used = 0, a.expiresAt = :expiresAt where a.attemptKey = :key and a.expiresAt <= :now")
    void restartIfExpired(String key, Instant now, Instant expiresAt);

    @Modifying
    @Query(value = "insert into auth_attempt (attempt_key, used, expires_at) values (:key, 0, :expiresAt)"
            + " on conflict do nothing", nativeQuery = true)
    void openIfAbsent(String key, Instant expiresAt);

    /** Trả về 0 khi đã hết lượt. */
    @Modifying
    @Query("update AuthAttempt a set a.used = a.used + 1 where a.attemptKey = :key and a.used < :limit")
    int takeOne(String key, int limit);

    @Modifying
    @Query("update AuthAttempt a set a.used = a.used - 1 where a.attemptKey = :key and a.used > 0")
    void giveBackOne(String key);

    @Query("select a.expiresAt from AuthAttempt a where a.attemptKey = :key")
    Optional<Instant> findExpiresAt(String key);

    @Modifying
    @Query("delete from AuthAttempt a where a.expiresAt <= :now")
    void deleteExpired(Instant now);
}
