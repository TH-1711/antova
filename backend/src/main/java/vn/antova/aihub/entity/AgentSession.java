package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;

/**
 * Một phiên làm việc với agent trên một gói đang dự thầu. ID của phiên cũng là mã lượt chạy bên ai-service,
 * nên mở lại cùng phiên không tạo lượt thứ hai.
 */
@Entity
@Table(name = "agent_session")
public class AgentSession {

    @Id
    private UUID id;

    private UUID companyId;
    private UUID bidId;

    @Enumerated(EnumType.STRING)
    private AgentSessionKind kind;

    @Enumerated(EnumType.STRING)
    private AiMode aiMode;

    private Instant createdAt;

    /** Số yêu cầu đã xác nhận nhưng không có nhóm, nên không giao được cho agent nào. Đếm lúc mở phiên. */
    private int skippedRequirements;

    /** true khi phiên còn việc, null khi đã xong. Cùng ràng buộc unique, mỗi gói mỗi loại chỉ có một phiên mở. */
    private Boolean open;

    protected AgentSession() {}

    public AgentSession(UUID companyId, UUID bidId, AgentSessionKind kind, int skippedRequirements, Instant createdAt) {
        this(UUID.randomUUID(), companyId, bidId, kind, skippedRequirements, createdAt);
    }

    /** Ghi lại phiên dưới mã mà ai-service đã nhận. */
    public AgentSession(
            UUID id, UUID companyId, UUID bidId, AgentSessionKind kind, int skippedRequirements, Instant createdAt) {
        this.id = id;
        this.companyId = companyId;
        this.bidId = bidId;
        this.kind = kind;
        this.createdAt = createdAt;
        this.skippedRequirements = skippedRequirements;
        this.open = true;
    }

    /** ai-service đã nhận lượt chạy và cho biết nó chạy bằng dữ liệu mẫu hay mô hình thật. */
    public void started(AiMode mode) {
        this.aiMode = mode;
    }

    public void close() {
        this.open = null;
    }

    public boolean isOpen() {
        return Boolean.TRUE.equals(open);
    }

    public boolean isStarted() {
        return aiMode != null;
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

    public AgentSessionKind getKind() {
        return kind;
    }

    public AiMode getAiMode() {
        return aiMode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getSkippedRequirements() {
        return skippedRequirements;
    }
}
