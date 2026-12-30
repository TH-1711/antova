package vn.antova.common.persistence;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;

/** Phần chung của mọi lần nhờ AI làm việc trên một gói đang dự thầu: soạn, hỏi đáp, quét rủi ro. */
@MappedSuperclass
public abstract class BidRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;

    @Enumerated(EnumType.STRING)
    private RunStatus status;

    @Enumerated(EnumType.STRING)
    private AiMode aiMode;

    private String failureReason;
    private Instant createdAt;

    /** true khi đang chạy, null khi đã xong. Cùng ràng buộc unique, mỗi gói chỉ có một lần đang chạy. */
    private Boolean running;

    protected BidRun() {}

    protected BidRun(UUID companyId, UUID bidId, Instant createdAt) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.createdAt = createdAt;
        this.status = RunStatus.PENDING;
        this.running = true;
    }

    protected void done(AiMode mode) {
        this.status = RunStatus.DONE;
        this.aiMode = mode;
        this.running = null;
    }

    public void fail(String reason) {
        this.status = RunStatus.FAILED;
        this.failureReason = reason;
        this.running = null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getBidId() {
        return bidId;
    }

    public RunStatus getStatus() {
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
}
