package vn.antova.riskradar.entity;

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

/** Một ca trượt thầu cũ. companyId trống là ca dùng chung, công ty nào cũng thấy nhưng không xóa được. */
@Entity
@Table(name = "loss_case")
public class LossCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private String title;
    private String category;
    private String reason;
    private String lesson;
    private Instant createdAt;

    /** Gói đã trượt. Trống với ca dùng chung, ca nhập tay, và khi gói đã bị xóa. */
    private UUID bidId;

    @Embedded
    private LostRequirement requirement;

    @Enumerated(EnumType.STRING)
    private LossCause cause;

    private boolean missedClarification;

    @Embedded
    private LossSource source;

    protected LossCase() {}

    public LossCase(UUID companyId, String title, String category, String reason, String lesson, Instant createdAt) {
        this.companyId = companyId;
        this.title = title;
        this.category = category;
        this.reason = reason;
        this.lesson = lesson;
        this.createdAt = createdAt;
    }

    /** Gắn ca với gói đã trượt. requirement trống khi thua vì lý do chung cho cả gói, như giá. */
    public void explain(
            UUID bidId, LostRequirement requirement, LossCause cause, boolean missedClarification, LossSource source) {
        this.bidId = bidId;
        this.requirement = requirement;
        this.cause = cause;
        this.missedClarification = missedClarification;
        this.source = source;
    }

    public boolean isShared() {
        return companyId == null;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCategory() {
        return category;
    }

    public String getReason() {
        return reason;
    }

    public String getLesson() {
        return lesson;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getBidId() {
        return bidId;
    }

    public LostRequirement getRequirement() {
        return requirement;
    }

    public LossCause getCause() {
        return cause;
    }

    public boolean isMissedClarification() {
        return missedClarification;
    }

    public LossSource getSource() {
        return source;
    }
}
