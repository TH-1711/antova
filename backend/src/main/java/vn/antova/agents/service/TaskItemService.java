package vn.antova.agents.service;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.TaskItemRequest;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.entity.MessageKind;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.aihub.service.DossierItemService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.DossierLockService;

/** Chọn mục hồ sơ cho task. Task đã duyệt thì chỉ Bid Manager chuyển được, bài chuyển hẳn sang mục mới. */
@Service
@Transactional
public class TaskItemService {

    private final TaskService taskService;
    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final TaskDossierService dossierService;
    private final DossierItemService itemService;
    private final DossierLockService lockService;

    public TaskItemService(TaskService taskService, TaskLogic taskLogic, TaskPolicyLogic policy,
            TaskDossierService dossierService, DossierItemService itemService, DossierLockService lockService) {
        this.taskService = taskService;
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.dossierService = dossierService;
        this.itemService = itemService;
        this.lockService = lockService;
    }

    public TaskResponse choose(CurrentUser current, UUID id, TaskItemRequest request) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        var done = task.getStatus() == TaskStatus.DONE;
        policy.require(done ? actor.admin() : policy.canWork(task, actor) || policy.canApprove(task, actor));
        var brief = task.getBrief();
        if (brief.parentId() != null || brief.assignerDepartmentId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "no_item", "Task này không soạn mục hồ sơ.");
        }
        lockService.requireUnlocked(current, brief.bidId());
        if (request.dossierItemId() != null && itemService.list(current, brief.bidId()).stream()
                .noneMatch(i -> i.id().equals(request.dossierItemId()) && i.removedReason() == null)) {
            throw ApiException.notFound("Không tìm thấy mục hồ sơ.");
        }
        var previous = task.getDossierItemId();
        task.file(request.dossierItemId(), request.none());
        taskLogic.addMessage(task, actor.name(), MessageKind.SYSTEM, "Đã đổi mục hồ sơ.");
        if (done) {
            dossierService.move(current, task, previous);
        }
        return taskService.get(current, id);
    }
}
