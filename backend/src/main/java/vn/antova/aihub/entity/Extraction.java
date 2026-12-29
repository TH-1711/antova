package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Một lần nhờ AI trích yêu cầu của gói thầu. Dữ liệu riêng của từng công ty. */
@Entity
@Table(name = "extraction")
public class Extraction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID tenderId;

    @Enumerated(EnumType.STRING)
    private ExtractionStatus status;

    private Instant createdAt;

    protected Extraction() {}

    public Extraction(UUID companyId, UUID tenderId, Instant createdAt) {
        this.companyId = companyId;
        this.tenderId = tenderId;
        this.createdAt = createdAt;
        this.status = ExtractionStatus.PENDING;
    }

    public void finish(ExtractionStatus result) {
        this.status = result;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenderId() {
        return tenderId;
    }

    public ExtractionStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
