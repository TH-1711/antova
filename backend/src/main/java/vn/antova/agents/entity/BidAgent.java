package vn.antova.agents.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Agent của một phòng trong đội của một gói. Cấu hình là bản chép riêng, sửa mẫu của công ty không đổi nó. */
@Entity
@Table(name = "bid_agent")
public class BidAgent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private UUID departmentId;

    @Embedded
    private AgentProfile profile;

    private boolean inTeam;
    private Instant updatedAt;

    protected BidAgent() {}

    public BidAgent(UUID companyId, UUID bidId, UUID departmentId, AgentProfile profile) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.departmentId = departmentId;
        configure(profile);
        this.inTeam = true;
    }

    public void configure(AgentProfile profile) {
        this.profile = profile;
        this.updatedAt = Instant.now();
    }

    /** Ra khỏi đội thì giữ dòng này, để task cũ vẫn còn tên agent và người đại diện. */
    public void setInTeam(boolean inTeam) {
        this.inTeam = inTeam;
        this.updatedAt = Instant.now();
    }

    public UUID getBidId() {
        return bidId;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public AgentProfile getProfile() {
        return profile;
    }

    public boolean isInTeam() {
        return inTeam;
    }
}
