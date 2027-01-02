package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.text.Hashes;

/** Một file trong hồ sơ dự thầu. Nội dung nặng, nên danh sách đọc bằng câu truy vấn không lấy cột content. */
@Entity
@Table(name = "bid_file")
public class BidFile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private String fileName;
    private String contentType;
    private long sizeBytes;
    private byte[] content;
    private String sha256;
    private UUID uploadedBy;
    private Instant uploadedAt;

    /** DOSSIER là file của bộ hồ sơ, ANSWER là file kèm câu trả lời của task. */
    private String purpose = "DOSSIER";
    private UUID dossierItemId;
    private boolean price;

    protected BidFile() {}

    public BidFile(UUID companyId, UUID bidId, String fileName) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.fileName = fileName;
    }

    public static BidFile answer(UUID companyId, UUID bidId, String fileName) {
        var file = new BidFile(companyId, bidId, fileName);
        file.purpose = "ANSWER";
        return file;
    }

    /** Đã là bảng giá thì giữ nguyên, kể cả khi bị thay bằng file khác cùng tên. */
    public void markPrice() {
        this.price = true;
    }

    public boolean isPrice() {
        return price;
    }

    public void place(UUID itemId) {
        this.dossierItemId = itemId;
    }

    public UUID getDossierItemId() {
        return dossierItemId;
    }

    /** Lần tải đầu hoặc tải đè file cùng tên. */
    public void store(String contentType, byte[] content, UUID userId, Instant now) {
        this.contentType = contentType;
        this.content = content;
        this.sizeBytes = content.length;
        this.sha256 = Hashes.sha256(content);
        this.uploadedBy = userId;
        this.uploadedAt = now;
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
