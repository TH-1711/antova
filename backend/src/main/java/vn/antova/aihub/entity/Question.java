package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRun;

/** Một câu hỏi cho TovaBot và câu trả lời. */
@Entity
@Table(name = "question")
public class Question extends BidRun {

    private String text;
    private String answer;

    protected Question() {}

    public Question(UUID companyId, UUID bidId, String text, Instant createdAt) {
        super(companyId, bidId, createdAt);
        this.text = text;
    }

    public void complete(AiMode mode, String answer) {
        done(mode);
        this.answer = answer;
    }

    public String getText() {
        return text;
    }

    public String getAnswer() {
        return answer;
    }
}
