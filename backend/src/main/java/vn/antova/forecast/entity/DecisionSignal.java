package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;

/**
 * Một điều AI rút ra từ câu lý do. AI chỉ nói chê điều gì; địa bàn, lĩnh vực, giá nào thì lấy từ gói thầu,
 * nên AI không bịa được giá trị.
 */
@Entity
@Table(name = "decision_signal")
public class DecisionSignal {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID decisionId;
    private UUID tenderId;

    @Enumerated(EnumType.STRING)
    private SignalTopic topic;

    private String quote;

    @Enumerated(EnumType.STRING)
    private AiMode aiMode;

    private Instant createdAt;
    private Instant removedAt;

    protected DecisionSignal() {}

    public DecisionSignal(TenderDecision decision, SignalTopic topic, String quote, AiMode aiMode, Instant now) {
        this.companyId = decision.getCompanyId();
        this.decisionId = decision.getId();
        this.tenderId = decision.getTenderId();
        this.topic = topic;
        this.quote = quote;
        this.aiMode = aiMode;
        this.createdAt = now;
    }

    /** Người dùng thấy sai thì bỏ. Giữ dòng lại để biết AI từng hiểu sai câu nào. */
    public void remove(Instant now) {
        if (removedAt == null) {
            removedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenderId() {
        return tenderId;
    }

    public SignalTopic getTopic() {
        return topic;
    }

    public String getQuote() {
        return quote;
    }

    public AiMode getAiMode() {
        return aiMode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
