package vn.antova.account.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Số lần đã thử trong một khoảng thời gian. Chỉ ghi bằng câu lệnh trong AuthAttemptRepo. */
@Entity
@Table(name = "auth_attempt")
public class AuthAttempt {

    @Id
    private String attemptKey;

    private int used;
    private Instant expiresAt;

    protected AuthAttempt() {}
}
