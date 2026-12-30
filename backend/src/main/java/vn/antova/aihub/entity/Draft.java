package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRun;

/** Một bản nháp do AI soạn cho một mục của hồ sơ, chờ người duyệt. */
@Entity
@Table(name = "draft")
public class Draft extends BidRun {

    @Enumerated(EnumType.STRING)
    private DraftKind kind;

    private String content;

    @Enumerated(EnumType.STRING)
    private DraftReview review;

    private String reviewNote;

    protected Draft() {}

    public Draft(UUID companyId, UUID bidId, DraftKind kind, Instant createdAt) {
        super(companyId, bidId, createdAt);
        this.kind = kind;
        this.review = DraftReview.WAITING;
    }

    public void complete(AiMode mode, String content) {
        done(mode);
        this.content = content;
    }

    public void review(DraftReview review, String note) {
        this.review = review;
        this.reviewNote = note;
    }

    public DraftKind getKind() {
        return kind;
    }

    public String getContent() {
        return content;
    }

    public DraftReview getReview() {
        return review;
    }

    public String getReviewNote() {
        return reviewNote;
    }
}
