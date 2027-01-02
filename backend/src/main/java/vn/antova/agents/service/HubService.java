package vn.antova.agents.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.antova.agents.logic.RequirementRoutingLogic;
import vn.antova.aihub.service.BidContextService;
import vn.antova.aihub.service.DossierItemService;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.service.MemberService;
import vn.antova.agents.dto.AgentRequest;
import vn.antova.agents.dto.HubRequest;
import vn.antova.agents.dto.HubResponse;
import vn.antova.agents.dto.HubSummaryResponse;
import vn.antova.agents.dto.TeamTemplateResponse;
import vn.antova.agents.entity.AgentProfile;
import vn.antova.agents.entity.BidAgent;
import vn.antova.agents.entity.BidOwner;
import vn.antova.agents.entity.TaskActor;
import vn.antova.agents.entity.TaskCount;
import vn.antova.agents.entity.TeamTemplate;
import vn.antova.agents.logic.AgentLogic;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.DepartmentResponse;
import vn.antova.company.service.DepartmentService;
import vn.antova.forecast.dto.BidResponse;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.DossierLockService;

/** Đội agent của một gói: tạo Hub, đọc và sửa đội. */
@Service
@Transactional
public class HubService {

    private final HubLogic hubLogic;
    private final AgentLogic agentLogic;
    private final TaskPolicyLogic policy;
    private final TaskLogic taskLogic;
    private final TaskService taskService;
    private final DepartmentService departmentService;
    private final MemberService memberService;
    private final BidService bidService;
    private final DossierLockService lockService;
    private final DossierItemService itemService;
    private final BidContextService bidContextService;
    private final RequirementRoutingLogic routing;

    public HubService(HubLogic hubLogic, AgentLogic agentLogic, TaskPolicyLogic policy, TaskLogic taskLogic,
            TaskService taskService,
            DepartmentService departmentService, MemberService memberService, BidService bidService,
            DossierLockService lockService, DossierItemService itemService, BidContextService bidContextService,
            RequirementRoutingLogic routing) {
        this.hubLogic = hubLogic;
        this.agentLogic = agentLogic;
        this.policy = policy;
        this.taskLogic = taskLogic;
        this.taskService = taskService;
        this.departmentService = departmentService;
        this.memberService = memberService;
        this.bidService = bidService;
        this.lockService = lockService;
        this.itemService = itemService;
        this.bidContextService = bidContextService;
        this.routing = routing;
    }

    /** Mọi gói đã tham gia, kể cả gói chưa có Hub để bấm tạo. Task chỉ đếm những gì người gọi xem được. */
    @Transactional(readOnly = true)
    public Page<HubSummaryResponse> list(CurrentUser current, int page, int perPage) {
        var bids = bidService.listJoined(current, page, perPage);
        var actor = taskService.actor(current);
        var counts = taskLogic.countByBid(current.companyId(), bids.map(BidResponse::id).getContent()).stream()
                .filter(c -> policy.canView(c.bidId(), c.departmentId(), c.assignerDepartmentId(), actor))
                .collect(Collectors.groupingBy(TaskCount::bidId));
        var agents = hubLogic.owners(current.companyId()).stream()
                .collect(Collectors.groupingBy(BidOwner::bidId));
        return bids.map(bid -> summary(bid, agents.get(bid.id()), counts.getOrDefault(bid.id(), List.of())));
    }

    private static HubSummaryResponse summary(BidResponse bid, List<BidOwner> team, List<TaskCount> counts) {
        var tasks = counts.stream().collect(Collectors.groupingBy(
                c -> c.status().name(), TreeMap::new, Collectors.summingLong(TaskCount::total)));
        var stuck = counts.stream().filter(c -> c.status().stuck()).mapToLong(TaskCount::total).sum();
        var agents = team == null ? 0 : (int) team.stream().filter(BidOwner::inTeam).count();
        return new HubSummaryResponse(bid, team != null, agents, tasks, stuck);
    }

    public List<TeamTemplateResponse> templates() {
        return Arrays.stream(TeamTemplate.values())
                .map(t -> new TeamTemplateResponse(t.name(), t.label(), t.departmentCodes()))
                .toList();
    }

    @Transactional(readOnly = true)
    public HubResponse get(CurrentUser current, UUID bidId) {
        bidService.get(current, bidId);
        var team = hubLogic.team(current.companyId(), bidId);
        var departments = departmentService.list(current);
        var members = team.isEmpty() ? fromTemplates(current, departments) : fromTeam(current, bidId, team);
        return new HubResponse(bidId, !team.isEmpty(), members);
    }

    /** Khóa dòng bid trước khi kiểm đã có Hub, để hai lệnh tạo chạy lần lượt. */
    public HubResponse create(CurrentUser current, HubRequest request) {
        requirePreparing(current, request.bidId());
        lockService.requireUnlocked(current, request.bidId());
        if (!hubLogic.team(current.companyId(), request.bidId()).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "hub_exists", "Gói này đã có Hub.");
        }
        var ids = request.agents().stream().map(HubRequest.Member::departmentId).collect(Collectors.toSet());
        if (ids.size() != request.agents().size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "duplicate_department", "Mỗi phòng chỉ có một agent.");
        }
        var saved = agentLogic.saved(current.companyId());
        var members = memberService.list(current);
        for (var member : request.agents()) {
            departmentService.requireActive(member.departmentId(), current.companyId());
            var profile = member.config() == null
                    ? copied(current, saved, member.departmentId(), members)
                    : checked(member.config(), member.departmentId(), members);
            hubLogic.add(current.companyId(), request.bidId(), member.departmentId(), profile);
        }
        itemService.createFrame(current, request.bidId(), departmentsWithRequirements(current, request.bidId()));
        return get(current, request.bidId());
    }

    private Set<String> departmentsWithRequirements(CurrentUser current, UUID bidId) {
        return routing.route(bidContextService.get(current, bidId).requirements()).keySet();
    }

    /** Bid Manager sửa hoặc thêm phòng. Người đại diện chỉ sửa cấu hình agent của mình trong gói này. */
    public HubResponse update(CurrentUser current, UUID bidId, UUID departmentId, AgentRequest request) {
        var team = editable(current, bidId);
        departmentService.get(current, departmentId);
        var actor = taskService.actor(current);
        var row = find(team, departmentId);
        if (!actor.admin()) {
            requireOwnRow(actor, row, bidId, request);
        }
        var members = memberService.list(current);
        if (row == null) {
            departmentService.requireActive(departmentId, current.companyId());
            hubLogic.add(current.companyId(), bidId, departmentId, checked(request, departmentId, members));
        } else {
            row.configure(actor.admin() ? checked(request, departmentId, members) : known(request));
            row.setInTeam(true);
        }
        return get(current, bidId);
    }

    /** Ra khỏi đội nhưng giữ dòng cấu hình và task đã giao. */
    public void remove(CurrentUser current, UUID bidId, UUID departmentId) {
        var team = editable(current, bidId);
        policy.require(taskService.actor(current).admin());
        var row = find(team, departmentId);
        if (row == null) {
            throw ApiException.notFound("Phòng này không có trong đội.");
        }
        if (row.isInTeam() && team.stream().filter(BidAgent::isInTeam).count() == 1) {
            throw new ApiException(HttpStatus.CONFLICT, "last_member", "Đội phải còn ít nhất một phòng.");
        }
        row.setInTeam(false);
    }

    private void requirePreparing(CurrentUser current, UUID bidId) {
        if (!"PREPARING".equals(bidService.get(current, bidId).status())) {
            throw new ApiException(HttpStatus.CONFLICT, "not_preparing", "Chỉ tạo Hub cho gói đang soạn hồ sơ.");
        }
    }

    private List<BidAgent> editable(CurrentUser current, UUID bidId) {
        lockService.requireUnlocked(current, bidId);
        var team = hubLogic.team(current.companyId(), bidId);
        if (team.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_hub", "Gói này chưa tạo Hub.");
        }
        return team;
    }

    private void requireOwnRow(TaskActor actor, BidAgent row, UUID bidId, AgentRequest request) {
        policy.require(row != null && row.isInTeam() && actor.represents(bidId, row.getDepartmentId()));
        var owner = row.getProfile().ownerUserId();
        policy.require(request.ownerUserId() == null ? owner == null : request.ownerUserId().equals(owner));
    }

    private AgentProfile known(AgentRequest request) {
        var profile = AgentService.toProfile(request);
        agentLogic.requireKnown(profile);
        return profile;
    }

    private AgentProfile checked(AgentRequest request, UUID departmentId, List<MemberResponse> members) {
        var profile = known(request);
        if (profile.ownerUserId() != null && !belongs(members, profile.ownerUserId(), departmentId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "owner_not_in_department",
                    "Người đại diện phải thuộc phòng này.");
        }
        return profile;
    }

    /** Người phụ trách của mẫu không thuộc phòng thì để trống: trưởng phòng đại diện. */
    private AgentProfile copied(CurrentUser current, Map<UUID, AgentProfile> saved, UUID departmentId,
            List<MemberResponse> members) {
        var department = departmentService.get(current, departmentId);
        var profile = agentLogic.profileOrDefault(saved, departmentId, department.code(), department.name());
        return inDepartment(profile, departmentId, members);
    }

    private static AgentProfile inDepartment(AgentProfile p, UUID departmentId, List<MemberResponse> members) {
        return p.ownerUserId() == null || belongs(members, p.ownerUserId(), departmentId) ? p : p.withOwner(null);
    }

    private static boolean belongs(List<MemberResponse> members, UUID userId, UUID departmentId) {
        return members.stream().anyMatch(m -> m.id().equals(userId) && departmentId.equals(m.departmentId()));
    }

    private static BidAgent find(List<BidAgent> team, UUID departmentId) {
        return team.stream().filter(a -> a.getDepartmentId().equals(departmentId)).findFirst().orElse(null);
    }

    private List<HubResponse.Member> fromTemplates(CurrentUser current, List<DepartmentResponse> departments) {
        var saved = agentLogic.saved(current.companyId());
        var members = memberService.list(current);
        var admin = memberService.current(current).admin();
        return departments.stream()
                .filter(DepartmentResponse::active)
                .map(d -> {
                    var profile = inDepartment(
                            agentLogic.profileOrDefault(saved, d.id(), d.code(), d.name()), d.id(), members);
                    return new HubResponse.Member(
                            AgentService.toResponse(d, profile, members, admin), profile.enabled());
                })
                .toList();
    }

    /** Theo thứ tự phòng ban của công ty. */
    private List<HubResponse.Member> fromTeam(CurrentUser current, UUID bidId, List<BidAgent> team) {
        var rows = team.stream().collect(Collectors.toMap(BidAgent::getDepartmentId, Function.identity()));
        var members = memberService.list(current);
        var actor = taskService.actor(current);
        return departmentService.list(current).stream()
                .filter(d -> rows.containsKey(d.id()))
                .map(d -> {
                    var row = rows.get(d.id());
                    var editable = actor.admin() || row.isInTeam() && actor.represents(bidId, d.id());
                    var profile = inDepartment(row.getProfile(), d.id(), members);
                    return new HubResponse.Member(
                            AgentService.toResponse(d, profile, members, editable), row.isInTeam());
                })
                .toList();
    }
}
