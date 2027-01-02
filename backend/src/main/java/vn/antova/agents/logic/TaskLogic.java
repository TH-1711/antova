package vn.antova.agents.logic;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.MessageKind;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskBrief;
import vn.antova.agents.entity.TaskCount;
import vn.antova.agents.entity.TaskMessage;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.repo.TaskMessageRepo;
import vn.antova.agents.repo.TaskRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskLogic {

    private static final int MAX_CHILDREN = 3;

    private final TaskRepo taskRepo;
    private final TaskMessageRepo messageRepo;

    public TaskLogic(TaskRepo taskRepo, TaskMessageRepo messageRepo) {
        this.taskRepo = taskRepo;
        this.messageRepo = messageRepo;
    }

    public List<Task> list(UUID companyId) {
        return taskRepo.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }

    public List<TaskCount> countByBid(UUID companyId, Collection<UUID> bidIds) {
        return bidIds.isEmpty() ? List.of() : taskRepo.countByBid(companyId, bidIds);
    }

    public Task get(UUID id, UUID companyId) {
        return taskRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy task."));
    }

    public Task propose(UUID companyId, UUID createdBy, TaskBrief brief) {
        if (brief.departmentId().equals(brief.assignerDepartmentId())) {
            throw conflict("same_department", "Không giao task cho chính phòng mình.");
        }
        if (brief.parentId() != null) {
            requireRoomForChild(get(brief.parentId(), companyId), brief);
        }
        return taskRepo.save(new Task(companyId, createdBy, brief));
    }

    /** Còn chỗ cho task con này, và chưa có task con đang sống cho cùng phòng. Dùng cho đề xuất của AI. */
    public boolean canAddChild(Task parent, TaskBrief child) {
        var brief = parent.getBrief();
        var children = liveChildren(parent);
        return brief.parentId() == null
                && !child.departmentId().equals(brief.assignerDepartmentId())
                && !child.departmentId().equals(child.assignerDepartmentId())
                && children.size() < MAX_CHILDREN
                && children.stream().noneMatch(c -> c.getBrief().departmentId().equals(child.departmentId()));
    }

    /** Tối đa 2 tầng, tối đa 3 task con, không giao ngược về phòng đã giao. */
    private void requireRoomForChild(Task parent, TaskBrief child) {
        var brief = parent.getBrief();
        if (brief.parentId() != null) {
            throw conflict("too_deep", "Task này đã là task con, không chia tiếp được.");
        }
        if (!brief.bidId().equals(child.bidId())) {
            throw conflict("other_bid", "Task con phải cùng gói thầu với task cha.");
        }
        if (child.departmentId().equals(brief.assignerDepartmentId())) {
            throw conflict("assign_back", "Không giao ngược về phòng đã giao task cha.");
        }
        if (liveChildren(parent).size() >= MAX_CHILDREN) {
            throw conflict("too_many_children", "Mỗi task có tối đa 3 task con.");
        }
    }

    private List<Task> liveChildren(Task parent) {
        return taskRepo.findByCompanyIdAndBriefParentId(parent.getCompanyId(), parent.getId()).stream()
                .filter(child -> child.getStatus() != TaskStatus.OBSOLETE)
                .toList();
    }

    public void move(Task task, TaskStatus next) {
        if (!task.getStatus().canBecome(next)) {
            throw conflict("wrong_state", "Task đang ở trạng thái không làm được việc này. Tải lại trang.");
        }
        if (next == TaskStatus.DONE && liveChildren(task).stream().anyMatch(c -> c.getStatus() != TaskStatus.DONE)) {
            throw conflict("children_open", "Còn task con chưa đóng.");
        }
        task.moveTo(next);
    }

    public TaskMessage addMessage(Task task, String author, MessageKind kind, String body) {
        return messageRepo.save(new TaskMessage(task, author, kind, body));
    }

    public List<TaskMessage> messages(Task task) {
        return messageRepo.findByCompanyIdAndTaskIdOrderByCreatedAt(task.getCompanyId(), task.getId());
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
