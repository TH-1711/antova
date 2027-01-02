package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một câu agent hỏi trong một việc cần bổ sung. capabilityKind là loại dữ liệu công ty mà câu hỏi cần. */
@Entity
@Table(name = "info_request_question")
public class InfoRequestQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID infoRequestId;
    private int seq;
    private String capabilityKind;
    private String question;
    private Integer pageNumber;

    protected InfoRequestQuestion() {}

    public InfoRequestQuestion(UUID infoRequestId, int seq, String capabilityKind, String question, Integer pageNumber) {
        this.infoRequestId = infoRequestId;
        this.seq = seq;
        this.capabilityKind = capabilityKind;
        this.question = question;
        this.pageNumber = pageNumber;
    }

    public UUID getInfoRequestId() {
        return infoRequestId;
    }

    public String getCapabilityKind() {
        return capabilityKind;
    }

    public String getQuestion() {
        return question;
    }

    public Integer getPageNumber() {
        return pageNumber;
    }
}
