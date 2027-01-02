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

/** Một lần quyết định về một gói. Đổi ý thì thêm dòng mới, nên không có hàm nào sửa dòng cũ. */
@Entity
@Table(name = "tender_decision")
public class TenderDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID tenderId;
    private UUID userId;

    @Enumerated(EnumType.STRING)
    private DecisionChoice choice;

    private String reason;
    private Instant createdAt;

    protected TenderDecision() {}

    public TenderDecision(
            UUID companyId, UUID tenderId, UUID userId, DecisionChoice choice, String reason, Instant now) {
        this.companyId = companyId;
        this.tenderId = tenderId;
        this.userId = userId;
        this.choice = choice;
        this.reason = reason;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getTenderId() {
        return tenderId;
    }

    public DecisionChoice getChoice() {
        return choice;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
