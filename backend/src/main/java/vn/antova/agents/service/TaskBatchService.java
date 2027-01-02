package vn.antova.agents.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.DossierLockService;

/** Gửi cả loạt task của một gói. Một task không gửi được thì không task nào được gửi. */
@Service
@Transactional
public class TaskBatchService {

    private final TaskWorkflowService workflowService;
    private final TaskService taskService;
    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final HubLogic hubLogic;
    private final DossierLockService lockService;

    public TaskBatchService(TaskWorkflowService workflowService, TaskService taskService, TaskLogic taskLogic,
            TaskPolicyLogic policy, HubLogic hubLogic, DossierLockService lockService) {
        this.workflowService = workflowService;
        this.taskService = taskService;
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.hubLogic = hubLogic;
        this.lockService = lockService;
    }

    /** Khóa dòng bid trước khi đọc task, nên bấm hai lần thì lần sau thấy task đã gửi và báo 409. */
    public List<TaskResponse> dispatch(CurrentUser current, UUID bidId, List<UUID> taskIds) {
        lockService.requireUnlocked(current, bidId);
        policy.require(taskService.actor(current).admin());
        if (hubLogic.team(current.companyId(), bidId).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_hub", "Gói này chưa tạo Hub.");
        }
        var ids = taskIds.stream().distinct().toList();
        for (var id : ids) {
            var task = taskLogic.get(id, current.companyId());
            if (!task.getBrief().bidId().equals(bidId)) {
                throw ApiException.notFound("Có task không thuộc gói này.");
            }
            if (task.getStatus() != TaskStatus.PROPOSED) {
                throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "Có task đã gửi hoặc đã bỏ. Tải lại trang.");
            }
        }
        return ids.stream().map(id -> workflowService.dispatch(current, id)).toList();
    }
}
