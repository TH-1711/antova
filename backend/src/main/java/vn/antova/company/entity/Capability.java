package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Một mục năng lực của công ty. Số tiền và ngày hết hạn chỉ có ở loại cần tới.
 * Mục có field là chỉ số để chấm: giá trị nằm ở amount.
 */
@Entity
@Table(name = "capability")
public class Capability {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;

    @Enumerated(EnumType.STRING)
    private CapabilityKind kind;

    private String name;
    private String detail;
    private BigDecimal amount;
    private LocalDate expiresOn;
    private String field;
    private String unit;
    private String missingDocs;
    private Instant confirmedAt;
    private UUID confirmedBy;

    protected Capability() {}

    public Capability(UUID companyId, CapabilityKind kind) {
        this.companyId = companyId;
        this.kind = kind;
    }

    public void describe(String name, String detail, BigDecimal amount, LocalDate expiresOn) {
        this.name = name;
        this.detail = detail;
        // Endpoint cũ không gửi amount cho mọi nhóm, còn chỉ số thì không được mất giá trị.
        if (amount != null || field == null) {
            this.amount = amount;
        }
        this.expiresOn = expiresOn;
        // Người đã xác nhận nội dung cũ, nên sửa gì cũng phải xác nhận lại.
        this.confirmedAt = null;
        this.confirmedBy = null;
    }

    public void measure(String field, String unit, List<String> missingDocs) {
        this.field = field;
        this.unit = unit;
        this.missingDocs = String.join(",", missingDocs);
    }

    /** Xác nhận lại giữ người và thời điểm cũ. */
    public void confirm(UUID userId, Instant now) {
        if (confirmedAt == null) {
            confirmedAt = now;
            confirmedBy = userId;
        }
    }

    public String getField() {
        return field;
    }

    public String getUnit() {
        return unit;
    }

    public List<String> getMissingDocs() {
        return missingDocs == null || missingDocs.isEmpty() ? List.of() : List.of(missingDocs.split(","));
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public UUID getId() {
        return id;
    }

    public CapabilityKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public String getDetail() {
        return detail;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getExpiresOn() {
        return expiresOn;
    }
}
