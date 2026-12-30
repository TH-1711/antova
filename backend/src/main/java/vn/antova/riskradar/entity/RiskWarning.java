package vn.antova.riskradar.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một cảnh báo, luôn dẫn tới một ca trượt cũ và một câu trong HSMT. */
@Entity
@Table(name = "risk_warning")
public class RiskWarning {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID riskScanId;
    private String title;
    private String detail;

    @Enumerated(EnumType.STRING)
    private RiskSeverity severity;

    private String lossCaseTitle;
    private int pageNumber;
    private String quote;

    protected RiskWarning() {}

    public RiskWarning(
            UUID riskScanId, String title, String detail, RiskSeverity severity,
            String lossCaseTitle, int pageNumber, String quote) {
        this.riskScanId = riskScanId;
        this.title = title;
        this.detail = detail;
        this.severity = severity;
        this.lossCaseTitle = lossCaseTitle;
        this.pageNumber = pageNumber;
        this.quote = quote;
    }

    public UUID getId() {
        return id;
    }

    public UUID getRiskScanId() {
        return riskScanId;
    }

    public String getTitle() {
        return title;
    }

    public String getDetail() {
        return detail;
    }

    public RiskSeverity getSeverity() {
        return severity;
    }

    public String getLossCaseTitle() {
        return lossCaseTitle;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public String getQuote() {
        return quote;
    }
}
