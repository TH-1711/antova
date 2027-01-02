package vn.antova.agents.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.account.service.MemberService;
import vn.antova.agents.dto.TaskRequest;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskActor;
import vn.antova.agents.entity.TaskBrief;
import vn.antova.agents.logic.AgentLogic;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.agents.logic.TaskRunLogic;
import vn.antova.agents.dto.TaskRunResponse;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.service.DepartmentService;
import vn.antova.forecast.service.BidService;

/** Xem và đề xuất task. Các thao tác đổi trạng thái nằm ở TaskWorkflowService. */
@Service
@Transactional
public class TaskService {

    private final TaskLogic taskLogic;
    private final TaskPolicyLogic policy;
    private final AgentLogic agentLogic;
    private final HubLogic hubLogic;
    private final MemberService memberService;
    private final DepartmentService departmentService;
    private final BidService bidService;
    private final JsonMapper json;
    private final TaskRunLogic runLogic;
    private final TaskItemPrefillService itemService;

    public TaskService(TaskLogic taskLogic, TaskPolicyLogic policy, AgentLogic agentLogic,
            HubLogic hubLogic, MemberService memberService, DepartmentService departmentService, BidService bidService,
            JsonMapper json, TaskRunLogic runLogic,
            TaskItemPrefillService itemService) {
        this.taskLogic = taskLogic;
        this.policy = policy;
        this.agentLogic = agentLogic;
        this.hubLogic = hubLogic;
        this.memberService = memberService;
        this.departmentService = departmentService;
        this.bidService = bidService;
        this.json = json;
        this.runLogic = runLogic;
        this.itemService = itemService;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(CurrentUser current, UUID bidId) {
        var actor = actor(current);
        var outdated = runLogic.outdated(current.companyId());
        return taskLogic.list(current.companyId()).stream()
                .filter(task -> bidId == null || task.getBrief().bidId().equals(bidId))
                .filter(task -> policy.canView(task, actor))
                .map(task -> toResponse(task, actor, List.of(), outdated.contains(task.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse get(CurrentUser current, UUID id) {
        var actor = actor(current);
        var task = visible(current, id, actor);
        var messages = taskLogic.messages(task).stream()
                .map(m -> new TaskResponse.Message(
                        m.getId(), m.getAuthorName(), m.getKind().name(), m.getBody(), m.getFileId(),
                        m.getCreatedAt()))
                .toList();
        return toResponse(task, actor, messages, runLogic.outdated(current.companyId()).contains(id));
    }

    /** Bid Manager giao từ chính mình, hoặc thay phòng của task cha. Người khác giao từ phòng mình. */
    public TaskResponse propose(CurrentUser current, TaskRequest request) {
        var actor = actor(current);
        bidService.get(current, request.bidId());
        departmentService.requireActive(request.departmentId(), current.companyId());
        hubLogic.requireInTeam(current.companyId(), request.bidId(), request.departmentId());
        var brief = new TaskBrief(request.bidId(), request.departmentId(), assigner(current, actor, request),
                request.parentId(), request.title().strip(), request.detail().strip(), request.actionCode(),
                request.deadline());
        var task = taskLogic.propose(current.companyId(), current.userId(), brief);
        itemService.prefill(current, task);
        return toResponse(task, actor, List.of(), false);
    }

    private UUID assigner(CurrentUser current, TaskActor actor, TaskRequest request) {
        var parent = request.parentId() == null ? null : visible(current, request.parentId(), actor);
        if (parent != null) {
            policy.require(policy.canWork(parent, actor));
        }
        if (actor.admin()) {
            return parent == null ? null : parent.getBrief().departmentId();
        }
        policy.require(actor.departmentId() != null);
        return actor.departmentId();
    }

    /** Task không được xem thì báo như không có. */
    Task visible(CurrentUser current, UUID id, TaskActor actor) {
        var task = taskLogic.get(id, current.companyId());
        if (!policy.canView(task, actor)) {
            throw ApiException.notFound("Không tìm thấy task.");
        }
        return task;
    }

    /** Mail của người đại diện phòng ở gói này, không chỉ định thì của trưởng phòng. null khi phòng chưa có ai. */
    String representativeEmail(CurrentUser current, TaskActor actor, UUID bidId, UUID departmentId) {
        var owner = actor.ownerOf(bidId, departmentId);
        return memberService.list(current).stream()
                .filter(m -> owner != null
                        ? m.id().equals(owner)
                        : m.lead() && departmentId.equals(m.departmentId()))
                .findFirst().map(m -> m.email()).orElse(null);
    }

    TaskActor actor(CurrentUser current) {
        var me = memberService.current(current);
        var owners = agentLogic.saved(current.companyId()).entrySet().stream()
                .filter(entry -> entry.getValue().ownerUserId() != null)
                .collect(Collectors.toMap(entry -> entry.getKey(), entry -> entry.getValue().ownerUserId()));
        return new TaskActor(me.id(), me.fullName(), me.admin(), me.lead(), me.departmentId(), owners,
                hubOwners(current));
    }

    /** Gói có Hub luôn có một mục, dù chưa ai được chỉ định. Người đã chuyển phòng thì không còn đại diện. */
    private Map<UUID, Map<UUID, UUID>> hubOwners(CurrentUser current) {
        var departmentOf = new HashMap<UUID, UUID>();
        memberService.list(current).forEach(m -> departmentOf.put(m.id(), m.departmentId()));
        var hubs = new HashMap<UUID, Map<UUID, UUID>>();
        for (var row : hubLogic.owners(current.companyId())) {
            var hub = hubs.computeIfAbsent(row.bidId(), id -> new HashMap<>());
            if (row.ownerUserId() != null && row.departmentId().equals(departmentOf.get(row.ownerUserId()))) {
                hub.put(row.departmentId(), row.ownerUserId());
            }
        }
        return hubs;
    }

    private JsonNode workPackage(Task task) {
        return task.getPackageJson() == null ? null : json.readTree(task.getPackageJson());
    }

    @Transactional(readOnly = true)
    public List<TaskRunResponse> runs(CurrentUser current, UUID id) {
        var task = visible(current, id, actor(current));
        return runLogic.runs(task).stream()
                .filter(run -> run.getResult() != null)
                .map(run -> new TaskRunResponse(run.getSeq(), run.isByAi(), run.getAuthor(), run.getFactsVersion(),
                        run.getResult(), run.getAiMode(), run.getCreatedAt()))
                .toList();
    }

    private TaskResponse toResponse(
            Task task, TaskActor actor, List<TaskResponse.Message> messages, boolean outdated) {
        var brief = task.getBrief();
        return new TaskResponse(task.getId(), brief.bidId(), brief.departmentId(), brief.assignerDepartmentId(),
                brief.parentId(), brief.title(), brief.detail(), brief.actionCode(), brief.deadline(),
                task.getStatus().name(), task.getResult(), workPackage(task), task.getAiMode(), task.getFailureReason(),
                task.getCreatedAt(), task.getUpdatedAt(), task.getSentAt(),
                policy.canApprove(task, actor), policy.canWork(task, actor),
                outdated, task.getDossierItemId(), task.isNoDossier(), messages);
    }
}
