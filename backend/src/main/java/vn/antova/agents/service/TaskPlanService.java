package vn.antova.agents.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.TaskResponse;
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

/** AI Manager đề xuất task cho các phòng từ yêu cầu HSMT. Chỉ đề xuất, Bid Manager duyệt gửi từng task. */
@Service
@Transactional
public class TaskPlanService {

    private static final Duration BEFORE_CLOSING = Duration.ofDays(3);
    static final int MAX_TITLE = 200;
    private static final int MAX_DETAIL = 4000;

    private final TaskService taskService;
    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final RequirementRoutingLogic routing;
    private final BidContextService bidContextService;
    private final DepartmentService departmentService;
    private final HubLogic hubLogic;
    private final TaskItemPrefillService itemPrefill;

    public TaskPlanService(TaskService taskService, TaskLogic taskLogic, TaskPolicyLogic policy,
            RequirementRoutingLogic routing, BidContextService bidContextService,
            DepartmentService departmentService, HubLogic hubLogic, TaskItemPrefillService itemPrefill) {
        this.taskService = taskService;
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.routing = routing;
        this.bidContextService = bidContextService;
        this.departmentService = departmentService;
        this.hubLogic = hubLogic;
        this.itemPrefill = itemPrefill;
    }

    /** Phòng đã có task của gói này thì không đề xuất thêm. Trả về các task mới. */
    public List<TaskResponse> propose(CurrentUser current, UUID bidId) {
        policy.require(taskService.actor(current).admin());
        var context = bidContextService.get(current, bidId);
        if (context.requirements().isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_requirements",
                    "Gói này chưa có yêu cầu HSMT. Nạp và trích HSMT trước.");
        }
        var team = hubLogic.team(current.companyId(), bidId);
        var departments = departmentService.list(current).stream()
                .filter(d -> d.active() && hubLogic.inTeam(team, d.id()))
                .toList();
        var taken = taskLogic.list(current.companyId()).stream()
                .filter(t -> t.getBrief().bidId().equals(bidId) && t.getBrief().parentId() == null)
                .filter(t -> t.getStatus() != TaskStatus.OBSOLETE)
                .map(t -> t.getBrief().departmentId())
                .collect(Collectors.toSet());
        var deadline = deadline(context.tender().closingAt());
        var created = routing.route(context.requirements()).entrySet().stream()
                .map(entry -> departments.stream()
                        .filter(d -> d.code().equals(entry.getKey()) && !taken.contains(d.id()))
                        .findFirst()
                        .map(d -> new TaskBrief(bidId, d.id(), null, null,
                                title(d.name(), context.tender().code()), detail(entry.getValue()), null, deadline))
                        .map(brief -> {
                            var task = taskLogic.propose(current.companyId(), current.userId(), brief);
                            itemPrefill.prefill(current, task);
                            return task.getId();
                        })
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
        return created.stream().map(id -> taskService.get(current, id)).toList();
    }

    static Instant deadline(Instant closing) {
        return closing == null ? null : closing.minus(BEFORE_CLOSING);
    }

    static String line(RequirementResponse r) {
        return "- %s: %s (trang %d)".formatted(r.name(), r.condition(), r.page());
    }

    private static String title(String department, String tenderCode) {
        return cut("Phần %s cho gói %s".formatted(department, tenderCode), MAX_TITLE);
    }

    static String detail(List<RequirementResponse> requirements) {
        var lines = requirements.stream()
                .map(TaskPlanService::line)
                .collect(Collectors.joining("\n"));
        return cut("Yêu cầu HSMT phòng phải đáp ứng:\n" + lines, MAX_DETAIL);
    }

    static String cut(String value, int max) {
        return value.substring(0, Math.min(value.length(), max));
    }
}
