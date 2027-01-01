package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRun;

/** Một lượt trao đổi khi chấm hồ sơ: tin người dùng gửi và lời agent đáp. Không phải kết quả chấm. */
@Entity
@Table(name = "score_turn")
public class ScoreTurn extends BidRun {

    private String message;
    private String reply;
    private String proposedField;
    private BigDecimal proposedValue;
    private String proposedUnit;
    private UUID askedRequirementId;
    private String askedField;

    protected ScoreTurn() {}

    public ScoreTurn(UUID companyId, UUID bidId, String message, Instant createdAt) {
        super(companyId, bidId, createdAt);
        this.message = message;
    }

    public void complete(AiMode mode, String reply) {
        done(mode);
        this.reply = reply;
    }

    public void propose(String field, BigDecimal value, String unit) {
        this.proposedField = field;
        this.proposedValue = value;
        this.proposedUnit = unit;
    }

    public void ask(UUID requirementId, String field) {
        this.askedRequirementId = requirementId;
        this.askedField = field;
    }

    public String getMessage() {
        return message;
    }

    public String getReply() {
        return reply;
    }

    public String getProposedField() {
        return proposedField;
    }

    public BigDecimal getProposedValue() {
        return proposedValue;
    }

    public String getProposedUnit() {
        return proposedUnit;
    }

    public UUID getAskedRequirementId() {
        return askedRequirementId;
    }

    public String getAskedField() {
        return askedField;
    }
}
