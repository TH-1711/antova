package vn.antova.aihub.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import vn.antova.common.text.Texts;

/** Một yêu cầu trích từ HSMT, luôn kèm số trang và câu trích để người kiểm tra lại. */
@Entity
@Table(name = "requirement")
public class Requirement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID extractionId;
    private String name;

    @Column(name = "condition_text")
    private String condition;

    private int pageNumber;
    private String quote;
    private String severity;

    @Enumerated(EnumType.STRING)
    private RequirementField field;

    private boolean confirmed;
    private boolean edited;
    private String originalName;
    private String originalCondition;

    @Enumerated(EnumType.STRING)
    private RequirementField originalField;

    protected Requirement() {}

    public Requirement(
            UUID extractionId, String name, String condition, int pageNumber, String quote, String severity,
            RequirementField field) {
        this.extractionId = extractionId;
        this.name = name;
        this.condition = condition;
        this.pageNumber = pageNumber;
        this.quote = quote;
        this.severity = severity;
        this.field = field;
    }

    /**
     * Tên và điều kiện null thì giữ nguyên, còn newField là loại sau khi sửa, null là chưa phân loại.
     * Đã sửa một lần thì giữ dấu đã sửa, kể cả khi bỏ xác nhận.
     */
    public void review(String newName, String newCondition, RequirementField newField, boolean nowConfirmed) {
        var nameChanged = newName != null && !oneLine(newName).equals(oneLine(name));
        var conditionChanged = newCondition != null && !newCondition.equals(Texts.clean(condition));
        if (nameChanged || conditionChanged || newField != field) {
            markEdited();
        }
        if (nameChanged) {
            name = newName;
        }
        if (conditionChanged) {
            condition = newCondition;
        }
        field = newField;
        confirmed = nowConfirmed;
    }

    /** Ô tên trên form chỉ có một dòng, nên khác nhau ở chỗ xuống dòng không tính là sửa. */
    private static String oneLine(String value) {
        return Texts.clean(value).replaceAll("\\s*\n\\s*", " ");
    }

    /** Chỉ lần sửa đầu tiên ghi lại giá trị AI trích, các lần sau không ghi đè. */
    private void markEdited() {
        if (!edited) {
            originalName = name;
            originalCondition = condition;
            originalField = field;
            edited = true;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getExtractionId() {
        return extractionId;
    }

    public String getName() {
        return name;
    }

    public String getCondition() {
        return condition;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public String getQuote() {
        return quote;
    }

    public String getSeverity() {
        return severity;
    }

    public RequirementField getField() {
        return field;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public boolean isEdited() {
        return edited;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getOriginalCondition() {
        return originalCondition;
    }

    public RequirementField getOriginalField() {
        return originalField;
    }
}
