package vn.antova.agents.service;

import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.TaskDispatched;
import vn.antova.agents.dto.TaskQueued;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.dto.TaskReviewRequest;
import vn.antova.agents.entity.MessageKind;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.logic.BidFactLogic;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;

/** Các thao tác làm đổi trạng thái của task. */
@Service
@Transactional
public class TaskWorkflowService {

    private final TaskService taskService;
    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final ApplicationEventPublisher events;
    private final TaskDossierService dossierService;
    private final HubLogic hubLogic;
    private final BidFactLogic factLogic;

    public TaskWorkflowService(TaskService taskService, TaskLogic taskLogic, TaskPolicyLogic policy,
            ApplicationEventPublisher events, TaskDossierService dossierService,
            HubLogic hubLogic, BidFactLogic factLogic) {
        this.taskService = taskService;
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.events = events;
        this.dossierService = dossierService;
        this.hubLogic = hubLogic;
        this.factLogic = factLogic;
    }

    public TaskResponse dispatch(CurrentUser current, UUID id) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canApprove(task, actor));
        if (task.getStatus() != TaskStatus.PROPOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "Task này đã được gửi hoặc đã bỏ.");
        }
        requireFacts(task);
        queue(current, task);
        taskLogic.addMessage(task, actor.name(), MessageKind.SYSTEM, "Đã duyệt gửi task.");
        var brief = task.getBrief();
        var recipient = taskService.representativeEmail(current, actor, brief.bidId(), brief.departmentId());
        events.publishEvent(new TaskDispatched(task.getCompanyId(), task.getId(), brief.title(), recipient));
        return taskService.get(current, id);
    }

    public TaskResponse review(CurrentUser current, UUID id, TaskReviewRequest request) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canApprove(task, actor));
        if (task.getStatus() != TaskStatus.REVIEW) {
            throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "Task chưa ở bước chờ duyệt.");
        }
        var comment = request.comment() == null ? "" : request.comment().strip();
        switch (request.decision()) {
            case "APPROVE" -> {
                taskLogic.move(task, TaskStatus.DONE);
                taskLogic.addMessage(task, actor.name(), MessageKind.SYSTEM, "Đã duyệt kết quả.");
                dossierService.collect(current, task);
            }
            case "RETURN" -> {
                requireComment(comment);
                taskLogic.addMessage(task, actor.name(), MessageKind.RETURN, comment);
                queue(current, task);
            }
            default -> {
                requireComment(comment);
                taskLogic.move(task, TaskStatus.BLOCKED);
                taskLogic.addMessage(task, actor.name(), MessageKind.RETURN, comment);
            }
        }
        return taskService.get(current, id);
    }

    /** Đang chờ trả lời mà phòng nhận nhắn thì đó là câu trả lời, task chạy tiếp. */
    public TaskResponse message(CurrentUser current, UUID id, String content) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canWork(task, actor) || policy.canApprove(task, actor));
        var answering = task.getStatus() == TaskStatus.NEEDS_ANSWER && policy.canWork(task, actor);
        taskLogic.addMessage(task, actor.name(), answering ? MessageKind.ANSWER : MessageKind.COMMENT,
                content.strip());
        if (answering) {
            queue(current, task);
        }
        return taskService.get(current, id);
    }

    /** Người của phòng nhận tự nộp hoặc sửa kết quả. */
    public TaskResponse submit(CurrentUser current, UUID id, String content) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canWork(task, actor));
        if (task.getStatus() == TaskStatus.RUNNING) {
            throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "AI đang chạy task này, chờ xong rồi sửa.");
        }
        taskLogic.move(task, TaskStatus.REVIEW);
        task.record(content.strip(), task.getAiMode());
        taskLogic.addMessage(task, actor.name(), MessageKind.SYSTEM, "Đã nộp kết quả chờ duyệt.");
        return taskService.get(current, id);
    }

    /** Bỏ đề xuất, hoặc cho task hết hiệu lực. */
    public TaskResponse cancel(CurrentUser current, UUID id) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canApprove(task, actor));
        taskLogic.move(task, TaskStatus.OBSOLETE);
        taskLogic.addMessage(task, actor.name(), MessageKind.SYSTEM, "Đã bỏ task.");
        return taskService.get(current, id);
    }

    /** Chạy lại task bị lỗi, bị kẹt, hoặc còn chờ chạy vì backend tắt giữa chừng. */
    public TaskResponse rerun(CurrentUser current, UUID id) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canWork(task, actor) || policy.canApprove(task, actor));
        if (task.getStatus() == TaskStatus.QUEUED) {
            events.publishEvent(new TaskQueued(current, task.getId()));
        } else if (task.getStatus() == TaskStatus.FAILED || task.getStatus() == TaskStatus.BLOCKED) {
            queue(current, task);
        } else {
            throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "Task này không cần chạy lại.");
        }
        return taskService.get(current, id);
    }

    /** Gói đã có Hub thì phải chốt số liệu chung trước khi gửi task. */
    private void requireFacts(Task task) {
        var bidId = task.getBrief().bidId();
        if (!hubLogic.team(task.getCompanyId(), bidId).isEmpty()
                && !factLogic.confirmed(task.getCompanyId(), bidId)) {
            throw new ApiException(HttpStatus.CONFLICT, "facts_not_confirmed",
                    "Chốt số liệu chung của gói trước khi gửi task.");
        }
    }

    private void queue(CurrentUser current, Task task) {
        hubLogic.requireInTeam(task.getCompanyId(), task.getBrief().bidId(), task.getBrief().departmentId());
        taskLogic.move(task, TaskStatus.QUEUED);
        events.publishEvent(new TaskQueued(current, task.getId()));
    }

    private static void requireComment(String comment) {
        if (comment.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "comment_required", "Ghi rõ lý do hoặc phần cần sửa.");
        }
    }
}
