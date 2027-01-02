package vn.antova.aihub.logic;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.entity.AgentSession;
import vn.antova.aihub.entity.InfoRequest;
import vn.antova.aihub.entity.InfoRequestQuestion;
import vn.antova.aihub.entity.InfoRequestStatus;
import vn.antova.aihub.repo.InfoRequestQuestionRepo;
import vn.antova.aihub.repo.InfoRequestRepo;
import vn.antova.common.web.ApiException;

/**
 * Quy tắc của việc cần bổ sung: agent dừng chờ người trả lời thì có đúng một việc, agent không còn chờ thì
 * việc tự đóng. Việc của công ty khác coi như không có.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class InfoRequestLogic {

    private static final String ASKING = "ANSWER";
    private static final String FAILED = "FAILED";
    private static final Set<String> NOT_ANSWERED = Set.of("NO_DATA", "FAILED");
    private static final int MAX_QUESTION = 500;
    private static final int MAX_ASKED = 100;

    private final InfoRequestRepo repo;
    private final InfoRequestQuestionRepo questionRepo;

    public InfoRequestLogic(InfoRequestRepo repo, InfoRequestQuestionRepo questionRepo) {
        this.repo = repo;
        this.questionRepo = questionRepo;
    }

    /**
     * Khớp các việc của phiên với ảnh chụp vừa đọc từ ai-service. Đọc bao nhiêu lần cũng chỉ có một việc cho
     * một lần agent dừng chờ. Phiên đã đóng thì không còn việc nào mở.
     */
    public void sync(AgentSession session, AgentRunView run) {
        var known = repo.findByCompanyIdAndAgentSessionId(session.getCompanyId(), session.getId());
        known.stream().filter(InfoRequest::isOpen).forEach(request -> {
            var task = taskOf(run, request.getAgent());
            if (!session.isOpen() || !asks(task, request.getTaskVersion())) {
                close(request, task);
            }
        });
        if (!session.isOpen()) {
            return;
        }
        run.tasks().stream()
                .filter(task -> ASKING.equals(task.interaction()) && !task.questions().isEmpty())
                .forEach(task -> record(session, task, known));
    }

    /** Phiên đóng mà không còn ảnh chụp để đối chiếu, nên không biết ai đã trả lời: việc đang mở đều bị bỏ. */
    public void cancelAll(AgentSession session) {
        repo.findByCompanyIdAndAgentSessionId(session.getCompanyId(), session.getId()).stream()
                .filter(InfoRequest::isOpen)
                .forEach(InfoRequest::cancel);
    }

    /** Người dùng vừa trả lời agent này, trong phiên hoặc từ danh sách việc. */
    public void answered(UUID companyId, UUID sessionId, String agent, UUID userId) {
        repo.findByCompanyIdAndAgentSessionId(companyId, sessionId).stream()
                .filter(request -> request.isOpen() && request.getAgent().equals(agent))
                .forEach(request -> request.answer(userId, Instant.now()));
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là việc có tồn tại. */
    public InfoRequest get(UUID companyId, UUID id) {
        return repo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy việc cần bổ sung này."));
    }

    /** status để trống là lấy mọi trạng thái. */
    public Page<InfoRequest> list(UUID companyId, String status, int page, int perPage) {
        var statuses = status.isEmpty() ? List.of(InfoRequestStatus.values()) : List.of(parse(status));
        return repo.findByCompanyIdAndStatusInOrderByCreatedAtDescIdDesc(
                companyId, statuses, PageRequest.of(page - 1, perPage));
    }

    public List<InfoRequest> listOfBid(UUID companyId, UUID bidId) {
        return repo.findTop50ByCompanyIdAndBidIdOrderByCreatedAtDescIdDesc(companyId, bidId);
    }

    /** Lấy một lần cho nhiều việc, gom theo ID của việc. */
    public Map<UUID, List<InfoRequestQuestion>> questionsOf(Collection<UUID> requestIds) {
        return questionRepo.findByInfoRequestIdInOrderByInfoRequestIdAscSeqAsc(requestIds).stream()
                .collect(Collectors.groupingBy(InfoRequestQuestion::getInfoRequestId));
    }

    private void record(AgentSession session, AgentRunView.Task task, List<InfoRequest> known) {
        var same = known.stream()
                .filter(r -> r.getAgent().equals(task.agent()) && r.getTaskVersion() == task.version())
                .findFirst();
        if (same.isPresent()) {
            // Agent hỏi lại đúng câu cũ sau khi chạy lại một lần bị lỗi. Việc đã được trả lời thì giữ nguyên.
            if (same.get().getStatus() == InfoRequestStatus.CANCELLED) {
                same.get().reopen();
            }
            return;
        }
        var request = repo.saveAndFlush(
                new InfoRequest(session, task.agent(), task.version(), askedAgents(task), Instant.now()));
        var questions = task.questions();
        for (int i = 0; i < questions.size(); i++) {
            var asked = questions.get(i);
            questionRepo.save(new InfoRequestQuestion(
                    request.getId(), i, asked.capabilityKind(), cut(asked.question(), MAX_QUESTION), asked.page()));
        }
    }

    /** Các agent đã được hỏi về đúng loại dữ liệu đang thiếu mà không có câu trả lời. */
    private static String askedAgents(AgentRunView.Task task) {
        var kinds = task.questions().stream().map(AgentRunView.Question::capabilityKind).collect(Collectors.toSet());
        var asked = task.consults().stream()
                .filter(c -> NOT_ANSWERED.contains(c.status()) && kinds.contains(c.kind()))
                .map(AgentRunView.Consult::to)
                .distinct()
                .collect(Collectors.joining(","));
        return cut(asked, MAX_ASKED);
    }

    /** Agent lỗi hoặc không còn trong lượt chạy thì câu hỏi bị bỏ. Còn lại là đã có người trả lời trong phiên. */
    private static void close(InfoRequest request, AgentRunView.Task task) {
        if (task == null || FAILED.equals(task.status()) || asks(task, request.getTaskVersion())) {
            request.cancel();
        } else {
            request.answer(null, Instant.now());
        }
    }

    private static boolean asks(AgentRunView.Task task, int version) {
        return task != null && ASKING.equals(task.interaction()) && task.version() == version;
    }

    private static AgentRunView.Task taskOf(AgentRunView run, String agent) {
        return run.tasks().stream().filter(task -> Objects.equals(task.agent(), agent)).findFirst().orElse(null);
    }

    private static InfoRequestStatus parse(String status) {
        try {
            return InfoRequestStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_status", "Trạng thái này không có.");
        }
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }
}
