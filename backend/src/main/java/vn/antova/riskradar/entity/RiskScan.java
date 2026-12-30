package vn.antova.riskradar.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRun;

/** Một lần so hồ sơ đang soạn với các ca trượt cũ. */
@Entity
@Table(name = "risk_scan")
public class RiskScan extends BidRun {

    protected RiskScan() {}

    public RiskScan(UUID companyId, UUID bidId, Instant createdAt) {
        super(companyId, bidId, createdAt);
    }

    public void complete(AiMode mode) {
        done(mode);
    }
}
