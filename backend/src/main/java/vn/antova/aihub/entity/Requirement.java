package vn.antova.aihub.entity;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    /** Độ dài cột guard_reason. */
    private static final int MAX_REASON = 1000;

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
    private boolean confirmed;
    private boolean edited;
    private String originalName;
    private String originalCondition;
    private String metric;
    private String op;
    private BigDecimal thresholdValue;
    private String thresholdUnit;
    private String requirementGroup;
    private boolean guardPassed = true;
    private String guardReason;

    protected Requirement() {}

    public Requirement(UUID extractionId, String name, String condition, int pageNumber, String quote, String severity) {
        this.extractionId = extractionId;
        this.name = name;
        this.condition = condition;
        this.pageNumber = pageNumber;
        this.quote = quote;
        this.severity = severity;
    }

    /** Bản chép cho lần trích mới, giữ cả phần người dùng đã sửa và xác nhận. */
    public Requirement carryTo(UUID newExtractionId, int newPage) {
        // 0: dịch vụ AI không định vị được câu trích, nên giữ số trang đang có.
        var page = newPage == 0 ? pageNumber : newPage;
        var copy = new Requirement(newExtractionId, name, condition, page, quote, severity);
        copy.confirmed = confirmed;
        copy.edited = edited;
        copy.originalName = originalName;
        copy.originalCondition = originalCondition;
        copy.measure(metric, op, thresholdValue, thresholdUnit);
        copy.assign(requirementGroup);
        copy.guardPassed = guardPassed;
        copy.guardReason = guardReason;
        return copy;
    }

    /** Trượt cổng chống bịa: câu trích hoặc ngưỡng chưa được chứng minh. */
    public void rejectByGuard(String reason) {
        this.guardPassed = false;
        this.guardReason = reason == null ? null : reason.substring(0, Math.min(reason.length(), MAX_REASON));
    }

    /** Dùng làm căn cứ cho AI được khi đạt cổng, hoặc người dùng đã tự sửa điều kiện và xác nhận. */
    public boolean isUsable() {
        return guardPassed || (confirmed && isConditionRewritten());
    }

    /** Điều kiện đã khác bản AI trích. Đổi tên không tính. */
    private boolean isConditionRewritten() {
        return !isThresholdCurrent();
    }

    /** Ngưỡng AI đọc cùng điều kiện. */
    public void measure(String metric, String op, BigDecimal value, String unit) {
        this.metric = metric;
        this.op = op;
        this.thresholdValue = value;
        this.thresholdUnit = unit;
    }

    /** Nhóm AI gán khi trích, quyết định agent nào nhận yêu cầu này. Trống thì không giao cho agent nào. */
    public void assign(String group) {
        this.requirementGroup = group;
    }

    /** Người dùng sửa điều kiện thì ngưỡng AI đọc không còn đúng với nội dung đang hiện. */
    public boolean isThresholdCurrent() {
        return !edited || Texts.clean(originalCondition).equals(Texts.clean(condition));
    }

    /** Ô null giữ nguyên. Đã sửa một lần thì giữ dấu đã sửa, kể cả khi bỏ xác nhận. */
    public void review(String newName, String newCondition, boolean nowConfirmed) {
        var nameChanged = newName != null && !oneLine(newName).equals(oneLine(name));
        var conditionChanged = newCondition != null && !newCondition.equals(Texts.clean(condition));
        if (nameChanged || conditionChanged) {
            markEdited();
        }
        if (nameChanged) {
            name = newName;
        }
        if (conditionChanged) {
            condition = newCondition;
        }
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
            edited = true;
        }
    }

    public String getMetric() {
        return metric;
    }

    public String getOp() {
        return op;
    }

    public BigDecimal getThresholdValue() {
        return thresholdValue;
    }

    public String getThresholdUnit() {
        return thresholdUnit;
    }

    public String getRequirementGroup() {
        return requirementGroup;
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

    public boolean isGuardPassed() {
        return guardPassed;
    }

    public String getGuardReason() {
        return guardReason;
    }
}
