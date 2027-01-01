package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một lý do một gói bị loại theo khẩu vị của công ty, ghi tại thời điểm lưu khẩu vị. */
@Entity
@Table(name = "tender_rejection")
public class TenderRejection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID tenderId;
    private String code;
    private String message;

    protected TenderRejection() {}

    public TenderRejection(UUID companyId, UUID tenderId, String code, String message) {
        this.companyId = companyId;
        this.tenderId = tenderId;
        this.code = code;
        this.message = message;
    }
}
