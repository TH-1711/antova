package vn.antova.agents.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;

    @Embedded
    private TaskBrief brief;

    @Enumerated(EnumType.STRING)
    private TaskStatus status;

    private String result;
    private String aiMode;
    private String failureReason;
    private String packageJson;
    private UUID createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant sentAt;
    private boolean reapprovalPending;
    private UUID dossierItemId;
    private boolean noDossier;

    protected Task() {}

    public Task(UUID companyId, UUID createdBy, TaskBrief brief) {
        this.companyId = companyId;
        this.createdBy = createdBy;
        this.brief = brief;
        this.status = TaskStatus.PROPOSED;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    /** Đã duyệt rồi mà chạy lại: chưa duyệt bản mới thì chưa khóa được hồ sơ. */
    public void setReapprovalPending(boolean pending) {
        this.reapprovalPending = pending;
    }

    public boolean isReapprovalPending() {
        return reapprovalPending;
    }

    /** Mục hồ sơ task này soạn. noDossier là người duyệt chọn không đưa vào hồ sơ. */
    public void file(UUID itemId, boolean none) {
        this.dossierItemId = none ? null : itemId;
        this.noDossier = none;
    }

    public UUID getDossierItemId() {
        return dossierItemId;
    }

    public boolean isNoDossier() {
        return noDossier;
    }

    /** Bên gọi phải kiểm canBecome trước. */
    public void moveTo(TaskStatus next) {
        this.status = next;
        this.updatedAt = Instant.now();
        if (next == TaskStatus.QUEUED && sentAt == null) {
            this.sentAt = updatedAt;
        }
    }

    public void record(String result, String aiMode) {
        this.result = result;
        this.aiMode = aiMode;
        this.failureReason = null;
        this.updatedAt = Instant.now();
    }

    /** Gói việc của lượt AI gần nhất. Người sửa tay kết quả thì phần này vẫn giữ. */
    public void attach(String json) {
        this.packageJson = json;
    }

    public void failed(String reason) {
        this.failureReason = reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public TaskBrief getBrief() {
        return brief;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public String getResult() {
        return result;
    }

    public String getAiMode() {
        return aiMode;
    }

    public String getPackageJson() {
        return packageJson;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
