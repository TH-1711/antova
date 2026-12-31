package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** File minh chứng. Nội dung nặng, nên danh sách đọc bằng câu truy vấn không lấy cột content. */
@Entity
@Table(name = "capability_file")
public class CapabilityFile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private String fileName;
    private String contentType;
    private long sizeBytes;
    private byte[] content;
    private UUID uploadedBy;
    private Instant uploadedAt;

    protected CapabilityFile() {}

    public CapabilityFile(UUID companyId, UUID uploadedBy, Instant uploadedAt) {
        this.companyId = companyId;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = uploadedAt;
    }

    public void store(String fileName, String contentType, byte[] content) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.content = content;
        this.sizeBytes = content.length;
    }

    public UUID getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public byte[] getContent() {
        return content;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
