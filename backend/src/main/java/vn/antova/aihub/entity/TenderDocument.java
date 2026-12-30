package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** HSMT dạng chữ mà một công ty nạp cho gói thầu. Nạp lại thì thay bản cũ. */
@Entity
@Table(name = "tender_document")
public class TenderDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID tenderId;
    private String content;
    private int pageCount;
    private Instant updatedAt;

    protected TenderDocument() {}

    public TenderDocument(UUID companyId, UUID tenderId) {
        this.companyId = companyId;
        this.tenderId = tenderId;
    }

    public void replace(String content, int pageCount, Instant now) {
        this.content = content;
        this.pageCount = pageCount;
        this.updatedAt = now;
    }

    public String getContent() {
        return content;
    }

    public int getPageCount() {
        return pageCount;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
