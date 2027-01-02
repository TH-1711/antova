package vn.antova.agents.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consultation")
public class Consultation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID userId;
    private UUID departmentId;
    private UUID bidId;
    private String question;
    private String answer;
    private boolean found;
    private String citationsJson;
    private String aiMode;
    private Instant createdAt;

    protected Consultation() {}

    public Consultation(
            UUID companyId, UUID userId, UUID departmentId, UUID bidId, String question, String answer,
            boolean found, String citationsJson, String aiMode) {
        this.companyId = companyId;
        this.userId = userId;
        this.departmentId = departmentId;
        this.bidId = bidId;
        this.question = question;
        this.answer = answer;
        this.found = found;
        this.citationsJson = citationsJson;
        this.aiMode = aiMode;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public UUID getBidId() {
        return bidId;
    }

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    public boolean isFound() {
        return found;
    }

    public String getCitationsJson() {
        return citationsJson;
    }

    public String getAiMode() {
        return aiMode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
