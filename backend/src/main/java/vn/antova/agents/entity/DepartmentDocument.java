package vn.antova.agents.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "department_document")
public class DepartmentDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID departmentId;
    private String title;
    private int version;
    private String content;

    @Enumerated(EnumType.STRING)
    private DocumentStatus status;

    private boolean shared;
    private LocalDate expiresOn;
    private UUID createdBy;
    private String approvedByName;
    private Instant createdAt;
    private Instant approvedAt;

    protected DepartmentDocument() {}

    public DepartmentDocument(
            UUID companyId, UUID departmentId, UUID createdBy, String title, int version, String content,
            LocalDate expiresOn) {
        this.companyId = companyId;
        this.departmentId = departmentId;
        this.createdBy = createdBy;
        this.title = title;
        this.version = version;
        this.content = content;
        this.expiresOn = expiresOn;
        this.status = DocumentStatus.DRAFT;
        this.createdAt = Instant.now();
    }

    public void approve(String approver) {
        this.status = DocumentStatus.APPROVED;
        this.approvedByName = approver;
        this.approvedAt = Instant.now();
    }

    /** Ngừng dùng thì cũng ngừng chia sẻ. */
    public void retire() {
        this.status = DocumentStatus.RETIRED;
        this.shared = false;
    }

    public void share(boolean value) {
        this.shared = value;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public String getTitle() {
        return title;
    }

    public int getVersion() {
        return version;
    }

    public String getContent() {
        return content;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public boolean isShared() {
        return shared;
    }

    public LocalDate getExpiresOn() {
        return expiresOn;
    }

    public String getApprovedByName() {
        return approvedByName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }
}
