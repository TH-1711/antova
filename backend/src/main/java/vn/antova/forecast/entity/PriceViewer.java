package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "bid_price_viewer")
public class PriceViewer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private UUID userId;

    protected PriceViewer() {}

    public PriceViewer(UUID companyId, UUID bidId, UUID userId) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.userId = userId;
    }

    public UUID getUserId() {
        return userId;
    }
}
