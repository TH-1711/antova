package vn.antova.agents.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task_message")
public class TaskMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID taskId;
    private String authorName;

    @Enumerated(EnumType.STRING)
    private MessageKind kind;

    private String body;
    private Instant createdAt;

    protected TaskMessage() {}

    public TaskMessage(Task task, String authorName, MessageKind kind, String body) {
        this.companyId = task.getCompanyId();
        this.taskId = task.getId();
        this.authorName = authorName;
        this.kind = kind;
        this.body = body;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getAuthorName() {
        return authorName;
    }

    public MessageKind getKind() {
        return kind;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
