package vn.antova.riskradar.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Mẫu kiểm của một công ty, soạn từ một ca trượt. Điều kiện là một chỉ số kèm phép so sánh, hoặc một nhóm
 * yêu cầu. Tên và lĩnh vực của ca được chụp lại; lossCaseId trống khi ca gốc đã bị xóa.
 */
@Entity
@Table(name = "check_template")
public class CheckTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID lossCaseId;
    private String lossCaseTitle;
    private String category;
    private String title;
    private String metric;
    private String requirementGroup;
    private String op;

    @Enumerated(EnumType.STRING)
    private TemplateStatus status;

    private String note;
    private Instant createdAt;
    private Instant decidedAt;

    protected CheckTemplate() {}

    public CheckTemplate(UUID companyId, LossCase source, Instant createdAt) {
        this.companyId = companyId;
        this.lossCaseId = source.getId();
        this.lossCaseTitle = source.getTitle();
        this.category = source.getCategory();
        this.createdAt = createdAt;
        this.status = TemplateStatus.DRAFT;
    }

    /** Ghi nội dung người soạn nhập. Nội dung mới chưa ai duyệt nên về bản nháp. */
    public void write(String newTitle, String newMetric, String newGroup, String newOp) {
        title = newTitle;
        metric = newMetric;
        requirementGroup = newGroup;
        op = newOp;
        status = TemplateStatus.DRAFT;
        note = null;
        decidedAt = null;
    }

    public void decide(TemplateStatus decision, String decisionNote, Instant at) {
        status = decision;
        note = decisionNote;
        decidedAt = at;
    }

    public boolean isApproved() {
        return status == TemplateStatus.APPROVED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getLossCaseId() {
        return lossCaseId;
    }

    public String getLossCaseTitle() {
        return lossCaseTitle;
    }

    public String getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getMetric() {
        return metric;
    }

    public String getRequirementGroup() {
        return requirementGroup;
    }

    public String getOp() {
        return op;
    }

    public TemplateStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }
}
