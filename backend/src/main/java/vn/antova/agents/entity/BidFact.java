package vn.antova.agents.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Một dòng trong bảng số liệu đã chốt. Dòng đầu bảng không có kind. */
@Entity
@Table(name = "bid_fact")
public class BidFact {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private UUID capabilityId;
    private String kind;
    private String name;
    private String detail;
    private BigDecimal amount;
    private LocalDate expiresOn;
    private int version;
    private Instant confirmedAt;

    protected BidFact() {}

    private BidFact(UUID companyId, UUID bidId, int version) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.name = "";
        this.detail = "";
        confirm(version);
    }

    public static BidFact header(UUID companyId, UUID bidId) {
        return new BidFact(companyId, bidId, 1);
    }

    public static BidFact item(BidFact header, FactValue value) {
        var fact = new BidFact(header.companyId, header.bidId, header.version);
        fact.capabilityId = value.capabilityId();
        fact.kind = value.kind();
        fact.name = value.name();
        fact.detail = value.detail();
        fact.amount = value.amount();
        fact.expiresOn = value.expiresOn();
        return fact;
    }

    public void confirm(int next) {
        this.version = next;
        this.confirmedAt = Instant.now();
    }

    public boolean isHeader() {
        return kind == null;
    }

    /** Mục nhập tay không có mục năng lực thì lấy mã của chính dòng này. */
    public FactValue value() {
        return new FactValue(capabilityId, kind, name, detail, amount, expiresOn);
    }

    public UUID getBidId() {
        return bidId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCapabilityId() {
        return capabilityId;
    }

    public int getVersion() {
        return version;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }
}
