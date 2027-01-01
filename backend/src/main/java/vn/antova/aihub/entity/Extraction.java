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
import vn.antova.common.persistence.AiMode;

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

    @Enumerated(EnumType.STRING)
    private AiMode aiMode;

    private String failureReason;
    private Instant createdAt;

    /** true khi đang chạy, null khi đã xong. Cùng ràng buộc unique, mỗi gói chỉ có một lần đang chạy. */
    private Boolean running;

    @Enumerated(EnumType.STRING)
    private ExtractionStep step;

    /** Số lần đã gọi AI, kể cả lần đang chạy. */
    private int attempts;

    /** Lần đổi bước cuối. Lâu không đổi nghĩa là job đã bỏ dở. */
    private Instant updatedAt;

    protected Extraction() {}

    public Extraction(UUID companyId, UUID tenderId, Instant createdAt) {
        this.companyId = companyId;
        this.tenderId = tenderId;
        this.createdAt = createdAt;
        this.status = ExtractionStatus.PENDING;
        this.running = true;
        this.step = ExtractionStep.QUEUED;
        this.updatedAt = createdAt;
    }

    public void done(AiMode mode) {
        this.status = ExtractionStatus.DONE;
        this.aiMode = mode;
        this.finish(ExtractionStep.DONE);
    }

    public void fail(String reason) {
        this.status = ExtractionStatus.FAILED;
        this.failureReason = reason;
        this.finish(ExtractionStep.FAILED);
    }

    private void finish(ExtractionStep last) {
        this.running = null;
        this.step = last;
        this.updatedAt = Instant.now();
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

    public AiMode getAiMode() {
        return aiMode;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public ExtractionStep getStep() {
        return step;
    }

    public int getAttempts() {
        return attempts;
    }
}
