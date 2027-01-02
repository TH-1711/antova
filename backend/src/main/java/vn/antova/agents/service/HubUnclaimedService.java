package vn.antova.agents.service;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.dto.UnclaimedRequest;
import vn.antova.agents.dto.UnclaimedResponse;
import vn.antova.agents.entity.TaskBrief;
import vn.antova.agents.entity.TaskStatus;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.RequirementRoutingLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.service.BidContextService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.DepartmentResponse;
import vn.antova.company.service.DepartmentService;
import vn.antova.forecast.service.DossierLockService;

/**
 * Yêu cầu HSMT của phòng không có trong đội. Không lưu riêng: dòng yêu cầu đã nằm trong chi tiết
 * của một task còn sống thì coi là có người nhận.
 */
@Service
@Transactional
public class HubUnclaimedService {

    private final TaskService taskService;
    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final HubLogic hubLogic;
    private final RequirementRoutingLogic routing;
    private final BidContextService bidContextService;
    private final DepartmentService departmentService;
    private final DossierLockService lockService;

    public HubUnclaimedService(TaskService taskService, TaskLogic taskLogic, TaskPolicyLogic policy,
            HubLogic hubLogic, RequirementRoutingLogic routing, BidContextService bidContextService,
            DepartmentService departmentService, DossierLockService lockService) {
        this.taskService = taskService;
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.hubLogic = hubLogic;
        this.routing = routing;
        this.bidContextService = bidContextService;
        this.departmentService = departmentService;
        this.lockService = lockService;
    }

    @Transactional(readOnly = true)
    public List<UnclaimedResponse> list(CurrentUser current, UUID bidId) {
        policy.require(taskService.actor(current).admin());
        var context = bidContextService.get(current, bidId);
        var team = hubLogic.team(current.companyId(), bidId);
        if (team.isEmpty()) {
            return List.of();
        }
        var departments = departmentService.list(current);
        var details = taskLogic.list(current.companyId()).stream()
                .filter(t -> t.getBrief().bidId().equals(bidId) && t.getBrief().parentId() == null)
                .filter(t -> t.getStatus() != TaskStatus.OBSOLETE)
                .map(t -> t.getBrief().detail())
                .toList();
        Predicate<RequirementResponse> open = r -> details.stream()
                .noneMatch(d -> d.contains(TaskPlanService.line(r)));
        return routing.route(context.requirements()).entrySet().stream()
                .flatMap(entry -> departments.stream()
                        .filter(d -> d.code().equals(entry.getKey()))
                        .filter(d -> !d.active() || !hubLogic.inTeam(team, d.id()))
                        .map(d -> new UnclaimedResponse(
                                d.code(), d.name(), entry.getValue().stream().filter(open).toList())))
                .filter(group -> !group.requirements().isEmpty())
                .toList();
    }

    public TaskResponse assign(CurrentUser current, UUID bidId, UnclaimedRequest request) {
        lockService.requireUnlocked(current, bidId);
        var group = list(current, bidId).stream()
                .filter(g -> g.departmentCode().equals(request.departmentCode()))
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT, "already_claimed", "Các yêu cầu này đã có phòng nhận. Tải lại trang."));
        DepartmentResponse target = departmentService.get(current, request.departmentId());
        departmentService.requireActive(target.id(), current.companyId());
        hubLogic.requireInTeam(current.companyId(), bidId, target.id());
        var tender = bidContextService.get(current, bidId).tender();
        var title = TaskPlanService.cut(
                "Phần %s (phòng vắng mặt) cho gói %s".formatted(group.departmentName(), tender.code()),
                TaskPlanService.MAX_TITLE);
        var brief = new TaskBrief(bidId, target.id(), null, null, title,
                TaskPlanService.detail(group.requirements()), null, TaskPlanService.deadline(tender.closingAt()));
        var id = taskLogic.propose(current.companyId(), current.userId(), brief).getId();
        return taskService.get(current, id);
    }
}
