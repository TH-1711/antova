package vn.antova.riskradar.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Ảnh chụp một mẫu kiểm đã duyệt, thuộc một phiên bản gói. */
@Entity
@Table(name = "field_pack_check")
public class FieldPackCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID fieldPackVersionId;
    private int sortOrder;
    private UUID templateId;
    private String title;
    private String metric;
    private String requirementGroup;
    private String op;
    private UUID lossCaseId;
    private String lossCaseTitle;

    protected FieldPackCheck() {}

    public FieldPackCheck(UUID fieldPackVersionId, int sortOrder, CheckTemplate template) {
        this.fieldPackVersionId = fieldPackVersionId;
        this.sortOrder = sortOrder;
        this.templateId = template.getId();
        this.title = template.getTitle();
        this.metric = template.getMetric();
        this.requirementGroup = template.getRequirementGroup();
        this.op = template.getOp();
        this.lossCaseId = template.getLossCaseId();
        this.lossCaseTitle = template.getLossCaseTitle();
    }

    public UUID getFieldPackVersionId() {
        return fieldPackVersionId;
    }

    public UUID getTemplateId() {
        return templateId;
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

    public UUID getLossCaseId() {
        return lossCaseId;
    }

    public String getLossCaseTitle() {
        return lossCaseTitle;
    }
}
