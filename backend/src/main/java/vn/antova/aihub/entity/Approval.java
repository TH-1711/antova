package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Một lần duyệt. contentHash là mã băm của thứ đã duyệt. */
@Entity
@Table(name = "approval")
public class Approval {

    /** Cổng 3 duyệt từng bản nháp, cổng 4 duyệt cả hồ sơ. */
    // TODO: cổng 2 (duyệt kế hoạch việc) chờ chức năng lập kế hoạch (M2-33).
    public static final int DRAFT_GATE = 3;

    public static final int DOSSIER_GATE = 4;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private int gate;
    private UUID draftId;
    private String contentHash;
    private UUID approvedBy;
    private Instant approvedAt;

    protected Approval() {}

    /** draftId để trống là duyệt cả hồ sơ. */
    public Approval(UUID companyId, UUID bidId, UUID draftId, String contentHash, UUID approvedBy, Instant now) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.gate = draftId == null ? DOSSIER_GATE : DRAFT_GATE;
        this.draftId = draftId;
        this.contentHash = contentHash;
        this.approvedBy = approvedBy;
        this.approvedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBidId() {
        return bidId;
    }

    public int getGate() {
        return gate;
    }

    public UUID getDraftId() {
        return draftId;
    }

    public String getContentHash() {
        return contentHash;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }
}
