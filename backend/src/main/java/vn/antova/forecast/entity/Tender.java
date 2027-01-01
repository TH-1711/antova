package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Gói thầu công khai trên cổng đấu thầu, dùng chung cho mọi công ty nên không có company_id. */
@Entity
@Table(name = "tender")
public class Tender {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String code;
    private String name;
    private String investor;
    private String category;
    private String province;
    private BigDecimal estimatedPrice;
    private Instant closingAt;

    protected Tender() {}

    public Tender(String code) {
        this.code = code;
    }

    public void describe(
            String name, String investor, String category, String province, BigDecimal estimatedPrice,
            Instant closingAt) {
        this.name = name;
        this.investor = investor;
        this.category = category;
        this.province = province;
        this.estimatedPrice = estimatedPrice;
        this.closingAt = closingAt;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getInvestor() {
        return investor;
    }

    public String getCategory() {
        return category;
    }

    public String getProvince() {
        return province;
    }

    public BigDecimal getEstimatedPrice() {
        return estimatedPrice;
    }

    public Instant getClosingAt() {
        return closingAt;
    }
}
