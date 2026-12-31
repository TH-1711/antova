package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một trang trong một file chứng minh cho một chỉ số. */
@Entity
@Table(name = "capability_evidence")
public class CapabilityEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID capabilityId;
    private UUID fileId;
    private int page;

    protected CapabilityEvidence() {}

    public CapabilityEvidence(UUID companyId, UUID capabilityId, UUID fileId, int page) {
        this.companyId = companyId;
        this.capabilityId = capabilityId;
        this.fileId = fileId;
        this.page = page;
    }

    public UUID getCapabilityId() {
        return capabilityId;
    }

    public UUID getFileId() {
        return fileId;
    }

    public int getPage() {
        return page;
    }
}
