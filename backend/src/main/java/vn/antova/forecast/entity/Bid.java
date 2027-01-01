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

/** Một gói thầu mà công ty đang theo. Dữ liệu riêng của từng công ty. */
@Entity
@Table(name = "bid")
public class Bid {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID tenderId;

    @Enumerated(EnumType.STRING)
    private BidStatus status;

    private Instant updatedAt;

    protected Bid() {}

    public Bid(UUID companyId, UUID tenderId, Instant now) {
        this.companyId = companyId;
        this.tenderId = tenderId;
        this.status = BidStatus.SAVED;
        this.updatedAt = now;
    }

    public void moveTo(BidStatus next, Instant now) {
        this.status = next;
        this.updatedAt = now;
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

    public BidStatus getStatus() {
        return status;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
