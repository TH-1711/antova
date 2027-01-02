package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Một việc cần bổ sung: agent của một phiên dừng ở bản taskVersion để chờ người trả lời. Mỗi lần dừng chờ
 * là một dòng, nhờ ràng buộc unique theo phiên, agent và số bản.
 */
@Entity
@Table(name = "info_request")
public class InfoRequest {

    @Id
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private UUID agentSessionId;
    private String agent;
    private int taskVersion;

    /** Các agent đã được hỏi trước mà không có dữ liệu, cách nhau bằng dấu phẩy. Trống khi chưa hỏi ai. */
    private String askedAgents;

    @Enumerated(EnumType.STRING)
    private InfoRequestStatus status;

    private Instant createdAt;
    private Instant answeredAt;
    private UUID answeredBy;

    /** Trống nghĩa là chưa báo cho ai. Phần gửi thư làm sau sẽ ghi thời điểm vào đây. */
    private Instant notifiedAt;

    protected InfoRequest() {}

    public InfoRequest(AgentSession session, String agent, int taskVersion, String askedAgents, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.companyId = session.getCompanyId();
        this.bidId = session.getBidId();
        this.agentSessionId = session.getId();
        this.agent = agent;
        this.taskVersion = taskVersion;
        this.askedAgents = askedAgents;
        this.status = InfoRequestStatus.OPEN;
        this.createdAt = createdAt;
    }

    /** answeredBy trống khi không biết ai trả lời, ví dụ việc được đóng lúc đọc lại phiên. */
    public void answer(UUID answeredBy, Instant at) {
        this.status = InfoRequestStatus.ANSWERED;
        this.answeredBy = answeredBy;
        this.answeredAt = at;
    }

    public void cancel() {
        this.status = InfoRequestStatus.CANCELLED;
    }

    /** Agent hỏi lại đúng câu cũ, ví dụ sau khi chạy lại một lần bị lỗi. */
    public void reopen() {
        this.status = InfoRequestStatus.OPEN;
    }

    public boolean isOpen() {
        return status == InfoRequestStatus.OPEN;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBidId() {
        return bidId;
    }

    public UUID getAgentSessionId() {
        return agentSessionId;
    }

    public String getAgent() {
        return agent;
    }

    public int getTaskVersion() {
        return taskVersion;
    }

    public String getAskedAgents() {
        return askedAgents;
    }

    public InfoRequestStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getAnsweredAt() {
        return answeredAt;
    }

    public UUID getAnsweredBy() {
        return answeredBy;
    }

    public Instant getNotifiedAt() {
        return notifiedAt;
    }
}
