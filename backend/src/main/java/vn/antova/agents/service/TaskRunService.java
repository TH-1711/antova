package vn.antova.agents.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.antova.agents.logic.TaskRunLogic;
import vn.antova.aihub.dto.LockRequested;
import vn.antova.common.web.ApiException;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.agents.dto.WorkPackage;
import vn.antova.agents.dto.WorkPackageInput;
import vn.antova.agents.entity.AgentProfile;
import vn.antova.agents.entity.BidAgent;
import vn.antova.agents.entity.MessageKind;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskBrief;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.logic.AgentLogic;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.dto.DepartmentResponse;
import vn.antova.company.service.DepartmentService;

/** Trạng thái của một lượt AI chạy task: nhận việc, ghi kết quả hoặc ghi lỗi. */
@Service
@Transactional
public class TaskRunService {

    private static final int MAX_REASON = 500;

    private final TaskLogic taskLogic;
    private final AgentLogic agentLogic;
    private final HubLogic hubLogic;
    private final DepartmentService departmentService;
    private final TaskContextService contextService;
    private final JsonMapper json;
    private final TaskRunLogic runLogic;

    public TaskRunService(TaskLogic taskLogic, AgentLogic agentLogic, HubLogic hubLogic, DepartmentService departmentService,
            TaskContextService contextService, JsonMapper json, TaskRunLogic runLogic) {
        this.taskLogic = taskLogic;
        this.agentLogic = agentLogic;
        this.hubLogic = hubLogic;
        this.departmentService = departmentService;
        this.contextService = contextService;
        this.json = json;
        this.runLogic = runLogic;
    }

    /** Trống khi task không còn chờ chạy, hoặc agent của phòng đang tắt và phòng tự làm. */
    public Optional<WorkPackageInput> start(CurrentUser user, UUID taskId) {
        var task = taskLogic.get(taskId, user.companyId());
        var departments = departmentService.list(user);
        var team = hubLogic.team(user.companyId(), task.getBrief().bidId());
        var agent = agent(user, task, departments, team);
        if (task.getStatus() != TaskStatus.QUEUED || !agent.enabled()) {
            return Optional.empty();
        }
        taskLogic.move(task, TaskStatus.RUNNING);
        runLogic.start(task, agent.name(), json.writeValueAsString(agent));
        return Optional.of(contextService.build(user, task, agent, reachable(task, departments, team)));
    }

    /** Task đã bị bỏ trong lúc chạy thì kết quả không được ghi. */
    public void complete(CurrentUser user, UUID taskId, String content, String aiMode, WorkPackage pack) {
        var task = taskLogic.get(taskId, user.companyId());
        if (task.getStatus() != TaskStatus.RUNNING) {
            return;
        }
        task.record(content, aiMode);
        task.attach(json.writeValueAsString(pack));
        runLogic.finish(task, content, aiMode);
        var departments = departmentService.list(user);
        var team = hubLogic.team(user.companyId(), task.getBrief().bidId());
        var name = agent(user, task, departments, team).name();
        pack.missing().forEach(q -> taskLogic.addMessage(task, name, MessageKind.QUESTION, q.question()));
        taskLogic.move(task, pack.missing().isEmpty() ? TaskStatus.REVIEW : TaskStatus.NEEDS_ANSWER);
        propose(user, task, pack.proposals(), reachable(task, departments, team));
    }

    public void fail(CurrentUser user, UUID taskId, String reason) {
        var task = taskLogic.get(taskId, user.companyId());
        if (task.getStatus() != TaskStatus.RUNNING) {
            return;
        }
        var message = reason == null ? "AI chưa làm được task này. Bấm chạy lại." : reason;
        task.failed(message.substring(0, Math.min(message.length(), MAX_REASON)));
        taskLogic.move(task, TaskStatus.FAILED);
    }

    /** Khóa hồ sơ hỏi trước: còn bài chạy lại chưa được duyệt thì chưa khóa. */
    @EventListener
    public void onLock(LockRequested event) {
        var pending = taskLogic.list(event.user().companyId()).stream()
                .anyMatch(t -> t.getBrief().bidId().equals(event.bidId()) && t.isReapprovalPending());
        if (pending) {
            throw new ApiException(HttpStatus.CONFLICT, "rerun_pending",
                    "Còn task chạy lại chưa được duyệt. Duyệt hoặc bỏ task đó rồi mới khóa.");
        }
    }

    /** Gói có Hub thì lấy cấu hình của gói, kể cả phòng vừa ra khỏi đội để còn tên agent. */
    private AgentProfile agent(
            CurrentUser user, Task task, List<DepartmentResponse> departments, List<BidAgent> team) {
        var id = task.getBrief().departmentId();
        var own = team.stream().filter(a -> a.getDepartmentId().equals(id)).findFirst();
        if (own.isPresent()) {
            return own.get().getProfile();
        }
        var department = departments.stream().filter(d -> d.id().equals(id)).findFirst().orElseThrow();
        return agentLogic.profileOrDefault(
                agentLogic.saved(user.companyId()), id, department.code(), department.name());
    }

    /** Phòng AI được biết và được đề xuất: phòng trong đội của gói, cộng phòng của chính task. */
    private List<DepartmentResponse> reachable(
            Task task, List<DepartmentResponse> departments, List<BidAgent> team) {
        return departments.stream()
                .filter(d -> d.id().equals(task.getBrief().departmentId()) || hubLogic.inTeam(team, d.id()))
                .toList();
    }

    /** Đề xuất thành task con chờ người đại diện phòng này duyệt gửi. Quá giới hạn thì bỏ qua. */
    private void propose(CurrentUser user, Task parent, List<WorkPackage.Proposal> proposals,
            List<DepartmentResponse> departments) {
        var brief = parent.getBrief();
        for (var proposal : proposals) {
            departments.stream()
                    .filter(d -> d.active() && d.code().equals(proposal.departmentCode()))
                    .findFirst()
                    .map(d -> new TaskBrief(brief.bidId(), d.id(), brief.departmentId(), parent.getId(),
                            proposal.title(), proposal.detail(), null, brief.deadline()))
                    .filter(child -> taskLogic.canAddChild(parent, child))
                    .ifPresent(child -> taskLogic.propose(user.companyId(), user.userId(), child));
        }
    }
}
