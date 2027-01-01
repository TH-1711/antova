package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;

/** Một phép kiểm: kết quả chấm của một yêu cầu. */
@Entity
@Table(name = "dossier_check")
public class DossierCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private int position;
    private String requirementId;
    private String status;
    private String severity;
    private String reason;
    private int page;
    /** Mã giấy còn thiếu, ngăn nhau bằng dấu phẩy. */
    private String missingDocs;

    protected DossierCheck() {}

    public DossierCheck(UUID companyId, UUID bidId, int position, String requirementId) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.position = position;
        this.requirementId = requirementId;
    }

    public void result(String status, String severity, String reason, int page, List<String> missingDocs) {
        this.status = status;
        this.severity = severity;
        this.reason = reason;
        this.page = page;
        this.missingDocs = String.join(",", missingDocs);
    }

    public String getRequirementId() {
        return requirementId;
    }

    public String getStatus() {
        return status;
    }

    public String getSeverity() {
        return severity;
    }

    public String getReason() {
        return reason;
    }

    public int getPage() {
        return page;
    }

    public List<String> getMissingDocs() {
        return missingDocs.isEmpty() ? List.of() : List.of(missingDocs.split(","));
    }
}
