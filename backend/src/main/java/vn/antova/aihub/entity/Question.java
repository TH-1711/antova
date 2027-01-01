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

    /** Chữ JSON do AI dựng, backend không đọc bên trong. */
    private String explanation;

    protected Question() {}

    public Question(UUID companyId, UUID bidId, String text, Instant createdAt) {
        super(companyId, bidId, createdAt);
        this.text = text;
    }

    public void complete(AiMode mode, String answer, String explanation) {
        done(mode);
        this.answer = answer;
        this.explanation = explanation;
    }

    public String getText() {
        return text;
    }

    public String getAnswer() {
        return answer;
    }

    public String getExplanation() {
        return explanation;
    }
}
