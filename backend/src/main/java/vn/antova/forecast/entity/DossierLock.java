package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Một lần khóa hồ sơ. Mở khóa ghi thêm vào dòng này, nên lịch sử còn đủ. */
@Entity
@Table(name = "dossier_lock")
public class DossierLock {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private int version;
    private UUID lockedBy;
    private Instant lockedAt;
    private String manifest;
    private UUID unlockedBy;
    private Instant unlockedAt;
    private String unlockReason;

    /** true khi đang khóa, null khi đã mở. Database dựa vào cột này để chỉ cho một khóa đang mở. */
    private Boolean openMarker;

    protected DossierLock() {}

    public DossierLock(UUID companyId, UUID bidId, int version, UUID lockedBy, Instant now, String manifest) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.version = version;
        this.lockedBy = lockedBy;
        this.lockedAt = now;
        this.manifest = manifest;
        this.openMarker = true;
    }

    public void unlock(UUID userId, Instant now, String reason) {
        this.unlockedBy = userId;
        this.unlockedAt = now;
        this.unlockReason = reason;
        this.openMarker = null;
    }

    public boolean isOpen() {
        return openMarker != null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBidId() {
        return bidId;
    }

    public int getVersion() {
        return version;
    }

    public UUID getLockedBy() {
        return lockedBy;
    }

    public Instant getLockedAt() {
        return lockedAt;
    }

    public String getManifest() {
        return manifest;
    }

    public UUID getUnlockedBy() {
        return unlockedBy;
    }

    public Instant getUnlockedAt() {
        return unlockedAt;
    }

    public String getUnlockReason() {
        return unlockReason;
    }
}
