package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Căn cứ của một bản nháp hoặc một câu trả lời. */
@Entity
@Table(name = "citation")
public class Citation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID draftId;
    private UUID questionId;
    private int pageNumber;
    private String quote;

    protected Citation() {}

    private Citation(UUID draftId, UUID questionId, int pageNumber, String quote) {
        this.draftId = draftId;
        this.questionId = questionId;
        this.pageNumber = pageNumber;
        this.quote = quote;
    }

    public static Citation ofDraft(UUID draftId, int pageNumber, String quote) {
        return new Citation(draftId, null, pageNumber, quote);
    }

    public static Citation ofQuestion(UUID questionId, int pageNumber, String quote) {
        return new Citation(null, questionId, pageNumber, quote);
    }

    public UUID getDraftId() {
        return draftId;
    }

    public UUID getQuestionId() {
        return questionId;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public String getQuote() {
        return quote;
    }
}
