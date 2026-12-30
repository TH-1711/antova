package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Một mục năng lực của công ty. Số tiền và ngày hết hạn chỉ có ở loại cần tới. */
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

    protected Capability() {}

    public Capability(UUID companyId, CapabilityKind kind) {
        this.companyId = companyId;
        this.kind = kind;
    }

    public void describe(String name, String detail, BigDecimal amount, LocalDate expiresOn) {
        this.name = name;
        this.detail = detail;
        this.amount = amount;
        this.expiresOn = expiresOn;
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
