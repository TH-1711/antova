package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Lần chấm mới nhất của một hồ sơ. Từng phép kiểm nằm ở DossierCheck. */
@Entity
@Table(name = "dossier_score")
public class DossierScore {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private String conclusion;
    private Instant scoredAt;

    protected DossierScore() {}

    public DossierScore(UUID companyId, UUID bidId) {
        this.companyId = companyId;
        this.bidId = bidId;
    }

    public void record(String conclusion, Instant now) {
        this.conclusion = conclusion;
        this.scoredAt = now;
    }

    public String getConclusion() {
        return conclusion;
    }

    public Instant getScoredAt() {
        return scoredAt;
    }
}
