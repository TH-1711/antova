package vn.antova.aihub.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một yêu cầu trích từ HSMT, luôn kèm số trang và câu trích để người kiểm tra lại. */
@Entity
@Table(name = "requirement")
public class Requirement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID extractionId;
    private String name;

    @Column(name = "condition_text")
    private String condition;

    private int pageNumber;
    private String quote;
    private String severity;

    protected Requirement() {}

    public Requirement(UUID extractionId, String name, String condition, int pageNumber, String quote, String severity) {
        this.extractionId = extractionId;
        this.name = name;
        this.condition = condition;
        this.pageNumber = pageNumber;
        this.quote = quote;
        this.severity = severity;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExtractionId() {
        return extractionId;
    }

    public String getName() {
        return name;
    }

    public String getCondition() {
        return condition;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public String getQuote() {
        return quote;
    }

    public String getSeverity() {
        return severity;
    }
}
