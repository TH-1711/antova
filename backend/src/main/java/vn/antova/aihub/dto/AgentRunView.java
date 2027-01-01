package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;

/**
 * Ảnh chụp một lượt agent do ai-service trả, khớp RunView trong ai-service/app/model/run.py. Từng task được
 * đưa nguyên cho frontend: interaction nói agent đang cần gì, actions là các việc người dùng được gửi lúc này.
 */
public record AgentRunView(UUID id, UUID bidId, AiMode mode, boolean busy, String interaction, List<Task> tasks) {

    public AgentRunView {
        tasks = tasks == null ? List.of() : tasks;
    }

    public record Task(
            String agent, String section, String status, int version, String draft, List<CitationData> citations,
            List<Problem> problems, List<Question> questions, String error, String errorText, String interaction,
            List<String> actions, String step) {

        public Task {
            citations = citations == null ? List.of() : citations;
        }

        /** Người dùng đã duyệt phần này. */
        public boolean isApproved() {
            return "DONE".equals(status) && draft != null;
        }
    }

    public record Problem(String code, String level, Integer page, String detail, String text) {}

    public record Question(String capabilityKind, String question, Integer page) {}

    /** Không còn agent nào chạy và không còn gì chờ người dùng. */
    public boolean isFinished() {
        return !busy && "NONE".equals(interaction);
    }
}
