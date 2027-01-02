package vn.antova.riskradar.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Một phiên bản gói lĩnh vực của một công ty. Đã phát hành thì không đổi. */
@Entity
@Table(name = "field_pack_version")
public class FieldPackVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private String category;
    private int version;
    private Instant publishedAt;

    protected FieldPackVersion() {}

    public FieldPackVersion(UUID companyId, String category, int version, Instant publishedAt) {
        this.companyId = companyId;
        this.category = category;
        this.version = version;
        this.publishedAt = publishedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getCategory() {
        return category;
    }

    public int getVersion() {
        return version;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
