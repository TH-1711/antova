package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Kế hoạch lựa chọn nhà thầu, dùng chung cho mọi công ty nên không có company_id. */
@Entity
@Table(name = "procurement_plan")
public class ProcurementPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String planCode;
    private String name;
    private String investor;
    private String category;
    private String province;
    private BigDecimal estimatedPrice;
    private LocalDate expectedMonth;
    private String sourceUrl;
    private boolean sample;
    private UUID tenderId;

    protected ProcurementPlan() {}

    public UUID getId() {
        return id;
    }

    public String getPlanCode() {
        return planCode;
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

    public LocalDate getExpectedMonth() {
        return expectedMonth;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public boolean isSample() {
        return sample;
    }
}
