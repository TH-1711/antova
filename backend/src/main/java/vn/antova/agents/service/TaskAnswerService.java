package vn.antova.agents.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.Attachment;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.dto.BidFileContent;
import vn.antova.forecast.service.BidFileService;

/** Trả lời task kèm file, và tải lại file đó. */
@Service
@Transactional
public class TaskAnswerService {

    private static final int MAX_TEXT = 20_000;

    private final TaskService taskService;
    private final TaskWorkflowService workflowService;
    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final BidFileService fileService;

    public TaskAnswerService(TaskService taskService, TaskWorkflowService workflowService, TaskLogic taskLogic,
            TaskPolicyLogic policy, BidFileService fileService) {
        this.taskService = taskService;
        this.workflowService = workflowService;
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.fileService = fileService;
    }

    /** Controller hỏi trước khi nhờ đọc PDF, để người không được trả lời không tốn lượt AI. */
    @Transactional(readOnly = true)
    public void requireCanAnswer(CurrentUser current, UUID id) {
        var actor = taskService.actor(current);
        var task = taskService.visible(current, id, actor);
        policy.require(policy.canWork(task, actor) || policy.canApprove(task, actor));
    }

    public TaskResponse answer(CurrentUser current, UUID id, String content, BidFileContent file, String text) {
        requireCanAnswer(current, id);
        var bidId = taskService.get(current, id).bidId();
        var saved = fileService.attach(current, bidId, file.fileName(), file.content());
        var body = (content.strip() + "\nĐính kèm: " + saved.fileName()).strip();
        var cut = text.substring(0, Math.min(text.length(), MAX_TEXT));
        return workflowService.message(current, id, body, new Attachment(saved.id(), cut));
    }

    /** Chỉ người xem được task mới tải được file của task. */
    @Transactional(readOnly = true)
    public BidFileContent file(CurrentUser current, UUID id, UUID fileId) {
        var task = taskService.visible(current, id, taskService.actor(current));
        if (taskLogic.messages(task).stream().noneMatch(m -> fileId.equals(m.getFileId()))) {
            throw ApiException.notFound("Không tìm thấy file.");
        }
        return fileService.attachment(current, task.getBrief().bidId(), fileId);
    }
}
