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

    /** true khi đang chạy, null khi đã xong. Cùng ràng buộc unique, mỗi gói chỉ có một lần đang chạy. */
    private Boolean running;

    protected Extraction() {}

    public Extraction(UUID companyId, UUID tenderId, Instant createdAt) {
        this.companyId = companyId;
        this.tenderId = tenderId;
        this.createdAt = createdAt;
        this.status = ExtractionStatus.PENDING;
        this.running = true;
    }

    public void finish(ExtractionStatus result) {
        this.status = result;
        this.running = null;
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
