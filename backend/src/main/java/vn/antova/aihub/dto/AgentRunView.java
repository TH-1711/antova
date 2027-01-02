package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;

/**
 * Ảnh chụp một lượt agent do ai-service trả, khớp RunView trong ai-service/app/model/run.py. Từng task được
 * đưa nguyên cho frontend: interaction nói agent đang cần gì, actions là các việc người dùng được gửi lúc này.
 * plan và summary do agent điều phối viết, trống khi lượt chạy không có agent điều phối.
 */
public record AgentRunView(
        UUID id, UUID bidId, AiMode mode, boolean busy, String interaction, List<Task> tasks, Plan plan,
        Summary summary) {

    private static final String NOTHING = "NONE";

    public AgentRunView {
        tasks = tasks == null ? List.of() : tasks;
    }

    /** Phiên đã đóng không nhận trả lời, nên không được hiện nút nào. */
    public AgentRunView withoutActions() {
        return new AgentRunView(
                id, bidId, mode, busy, NOTHING, tasks.stream().map(Task::withoutActions).toList(), plan, summary);
    }

    public record Task(
            String agent, String section, String status, int version, String draft, List<CitationData> citations,
            List<Problem> problems, List<Question> questions, String error, String errorText, String interaction,
            List<String> actions, String step, List<Consult> consults) {

        public Task {
            citations = citations == null ? List.of() : citations;
            questions = questions == null ? List.of() : questions;
            consults = consults == null ? List.of() : consults;
        }

        /** Người dùng đã duyệt phần này. */
        public boolean isApproved() {
            return "DONE".equals(status) && draft != null;
        }

        /** Như cũ nhưng không mời người dùng làm gì, cho phiên đã đóng. */
        Task withoutActions() {
            return new Task(agent, section, status, version, draft, citations, problems, questions, error, errorText,
                    NOTHING, List.of(), step, consults);
        }
    }

    /** lossCase chỉ có khi bước soi thấy bản nháp lặp lại lý do của một ca trượt cũ. */
    public record Problem(String code, String level, Integer page, String detail, String text, LossCase lossCase) {}

    /** Ca trượt như lúc mở phiên, nên vẫn đọc được khi ca gốc đã bị xóa. */
    public record LossCase(String id, String title, String reason, String lesson) {}

    public record Question(String capabilityKind, String question, Integer page) {}

    /**
     * Một câu hỏi của agent này về dữ liệu loại kind của phòng khác. to là agent được hỏi, hoặc "user" khi agent
     * điều phối chuyển thẳng cho người dùng. status là ANSWERED, NO_DATA, FAILED hoặc TO_USER. answer chỉ có khi
     * ANSWERED. reason là lý do của agent điều phối, trống khi câu hỏi đi theo bảng chủ dữ liệu.
     */
    public record Consult(String to, String kind, String question, String status, String answer, String reason) {}

    /**
     * Agent điều phối giao việc cho phòng nào, dặn gì, bỏ qua phòng nào và vì sao. fallback là true khi nó không
     * lập được kế hoạch và việc được chia theo nhóm yêu cầu. Skip.requirements là số yêu cầu của phòng đó không
     * được soạn trong lượt này, lớn hơn 0 chỉ khi agent điều phối chủ động bỏ qua một phòng có yêu cầu.
     */
    public record Plan(List<Assignment> assigned, List<Skip> skipped, boolean fallback) {}

    public record Assignment(String agent, String brief) {}

    public record Skip(String agent, String reason, int requirements) {}

    /**
     * Lời tổng kết của agent điều phối mỗi khi mọi agent dừng lại. fallback là true khi lời này do hệ thống
     * ghép từ trạng thái các phần.
     */
    public record Summary(String text, List<String> nextSteps, boolean fallback) {}

    /** Không còn agent nào chạy và không còn gì chờ người dùng. */
    public boolean isFinished() {
        return !busy && NOTHING.equals(interaction);
    }
}
