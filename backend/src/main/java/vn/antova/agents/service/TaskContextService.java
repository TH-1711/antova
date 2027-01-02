package vn.antova.agents.service;

import java.time.ZoneId;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.WorkPackageInput;
import vn.antova.agents.entity.AgentProfile;
import vn.antova.agents.entity.MessageKind;
import vn.antova.agents.entity.Task;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.aihub.dto.BidContext;
import vn.antova.aihub.dto.LossCasesNeeded;
import vn.antova.aihub.service.BidContextService;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.dto.DepartmentResponse;

/** Gom dữ liệu gửi AI cho một task, chỉ lấy phần agent của phòng được đọc. */
@Service
@Transactional(readOnly = true)
public class TaskContextService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final BidContextService bidContextService;
    private final TaskLogic taskLogic;
    private final ApplicationEventPublisher events;

    public TaskContextService(
            BidContextService bidContextService, TaskLogic taskLogic, ApplicationEventPublisher events) {
        this.bidContextService = bidContextService;
        this.taskLogic = taskLogic;
        this.events = events;
    }

    WorkPackageInput build(
            CurrentUser user, Task task, AgentProfile agent, List<DepartmentResponse> departments) {
        var brief = task.getBrief();
        var full = bidContextService.get(user, brief.bidId());
        var scopes = agent.dataScopes();
        var context = new BidContext(
                full.tender(),
                scopes.contains("TENDER_DOCUMENT") ? full.requirements() : List.of(),
                scopes.contains("CAPABILITY") ? full.capabilities() : List.of());
        var messages = taskLogic.messages(task);
        var note = messages.stream().filter(m -> m.getKind() == MessageKind.RETURN)
                .reduce((first, second) -> second).map(m -> m.getBody()).orElse(null);
        var answers = messages.stream().filter(m -> m.getKind() == MessageKind.ANSWER).map(m -> m.getBody()).toList();
        var previous = task.getResult() == null ? null : new WorkPackageInput.Previous(task.getResult(), note);
        var closing = full.tender().closingAt();
        return new WorkPackageInput(
                agent(agent, departmentName(departments, task)),
                new WorkPackageInput.Brief(brief.title(), brief.detail(), brief.actionCode()),
                context, lossCases(user, full, scopes), closing == null ? null : closing.atZone(ZONE).toLocalDate(),
                previous, answers, others(departments, task));
    }

    private static WorkPackageInput.Agent agent(AgentProfile p, String department) {
        return new WorkPackageInput.Agent(
                department, p.name(), p.description(), p.rules(), p.actions(), p.steps(), p.tools());
    }

    private static String departmentName(List<DepartmentResponse> departments, Task task) {
        return departments.stream().filter(d -> d.id().equals(task.getBrief().departmentId()))
                .map(DepartmentResponse::name).findFirst().orElse("");
    }

    private static List<WorkPackageInput.Department> others(List<DepartmentResponse> departments, Task task) {
        return departments.stream()
                .filter(d -> d.active() && !d.id().equals(task.getBrief().departmentId()))
                .map(d -> new WorkPackageInput.Department(d.code(), d.name()))
                .toList();
    }

    private List<Object> lossCases(CurrentUser user, BidContext context, List<String> scopes) {
        if (!scopes.contains("LOSS_CASES")) {
            return List.of();
        }
        var needed = LossCasesNeeded.toWrite(user, context.tender(), context.requirements());
        events.publishEvent(needed);
        return needed.cases();
    }
}
