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

    /** Cổng 2 duyệt kế hoạch soạn, cổng 3 duyệt từng bản nháp, cổng 4 duyệt cả hồ sơ. */
    // TODO(M2-33): kế hoạch đang là ba mục cố định. Có đội agent (agent-runs) thì cổng 2 duyệt đội được đề xuất.
    public static final int PLAN_GATE = 2;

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

    /** draftId chỉ có ở cổng 3. */
    public Approval(
            UUID companyId, UUID bidId, int gate, UUID draftId, String contentHash, UUID approvedBy, Instant now) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.gate = gate;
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
