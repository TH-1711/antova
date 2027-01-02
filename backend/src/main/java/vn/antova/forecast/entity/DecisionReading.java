package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.RunStatus;

/** Lần nhờ AI đọc câu lý do của một quyết định. Mỗi quyết định nhiều nhất một lần. */
@Entity
@Table(name = "decision_reading")
public class DecisionReading {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID decisionId;

    @Enumerated(EnumType.STRING)
    private RunStatus status;

    @Enumerated(EnumType.STRING)
    private AiMode aiMode;

    private String failureReason;
    private Instant createdAt;

    protected DecisionReading() {}

    public DecisionReading(UUID companyId, UUID decisionId, Instant now) {
        this.companyId = companyId;
        this.decisionId = decisionId;
        this.status = RunStatus.PENDING;
        this.createdAt = now;
    }

    public void complete(AiMode mode) {
        this.status = RunStatus.DONE;
        this.aiMode = mode;
    }

    public void fail(String reason) {
        this.status = RunStatus.FAILED;
        this.failureReason = reason;
    }

    public boolean isPending() {
        return status == RunStatus.PENDING;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDecisionId() {
        return decisionId;
    }
}
