package vn.antova.agents.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agent_config")
public class AgentConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID departmentId;

    @Embedded
    private AgentProfile profile;

    private Instant updatedAt;

    protected AgentConfig() {}

    public AgentConfig(UUID companyId, UUID departmentId, AgentProfile profile) {
        this.companyId = companyId;
        this.departmentId = departmentId;
        update(profile);
    }

    public void update(AgentProfile profile) {
        this.profile = profile;
        this.updatedAt = Instant.now();
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public AgentProfile getProfile() {
        return profile;
    }
}
