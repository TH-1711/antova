package vn.antova.agents.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Một lần chạy task, của AI hoặc người nộp tay. Kết quả trống là lượt AI chưa xong hoặc bị lỗi. */
@Entity
@Table(name = "task_run")
public class TaskRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID taskId;
    private int seq;
    private boolean byAi;
    private String author;
    private String config;
    private int factsVersion;
    private String result;
    private String aiMode;
    private Instant createdAt;

    protected TaskRun() {}

    public TaskRun(Task task, int seq, boolean byAi, String author, String config, int factsVersion) {
        this.companyId = task.getCompanyId();
        this.taskId = task.getId();
        this.seq = seq;
        this.byAi = byAi;
        this.author = author;
        this.config = config;
        this.factsVersion = factsVersion;
        this.createdAt = Instant.now();
    }

    public void finish(String result, String aiMode) {
        this.result = result;
        this.aiMode = aiMode;
    }

    public int getSeq() {
        return seq;
    }

    public boolean isByAi() {
        return byAi;
    }

    public String getAuthor() {
        return author;
    }

    public int getFactsVersion() {
        return factsVersion;
    }

    public String getResult() {
        return result;
    }

    public String getAiMode() {
        return aiMode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
