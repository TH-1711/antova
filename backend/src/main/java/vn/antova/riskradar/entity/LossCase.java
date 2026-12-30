package vn.antova.riskradar.entity;

import jakarta.persistence.Entity;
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

    protected LossCase() {}

    public LossCase(UUID companyId, String title, String category, String reason, String lesson, Instant createdAt) {
        this.companyId = companyId;
        this.title = title;
        this.category = category;
        this.reason = reason;
        this.lesson = lesson;
        this.createdAt = createdAt;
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
}
