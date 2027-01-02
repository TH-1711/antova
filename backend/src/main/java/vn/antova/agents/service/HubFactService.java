package vn.antova.agents.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.FactRequest;
import vn.antova.agents.dto.FactResponse;
import vn.antova.agents.entity.BidAgent;
import vn.antova.agents.entity.BidFact;
import vn.antova.agents.entity.FactValue;
import vn.antova.agents.logic.BidFactLogic;
import vn.antova.agents.logic.HubLogic;
import vn.antova.agents.logic.TaskPolicyLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityResponse;
import vn.antova.company.service.CapabilityService;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.DossierLockService;

/** Đọc và chốt số liệu chung của một gói. */
@Service
@Transactional
public class HubFactService {

    private final HubLogic hubLogic;
    private final BidFactLogic factLogic;
    private final TaskPolicyLogic policy;
    private final TaskService taskService;
    private final CapabilityService capabilityService;
    private final BidService bidService;
    private final DossierLockService lockService;

    public HubFactService(HubLogic hubLogic, BidFactLogic factLogic, TaskPolicyLogic policy, TaskService taskService,
            CapabilityService capabilityService, BidService bidService, DossierLockService lockService) {
        this.hubLogic = hubLogic;
        this.factLogic = factLogic;
        this.policy = policy;
        this.taskService = taskService;
        this.capabilityService = capabilityService;
        this.bidService = bidService;
        this.lockService = lockService;
    }

    /** Bid Manager và người của phòng trong đội đọc được. */
    @Transactional(readOnly = true)
    public FactResponse get(CurrentUser current, UUID bidId) {
        bidService.get(current, bidId);
        var team = team(current, bidId);
        var actor = taskService.actor(current);
        policy.require(actor.admin() || team.stream()
                .anyMatch(a -> a.isInTeam() && a.getDepartmentId().equals(actor.departmentId())));
        return response(factLogic.rows(current.companyId(), bidId));
    }

    public FactResponse confirm(CurrentUser current, UUID bidId, FactRequest request) {
        lockService.requireUnlocked(current, bidId);
        policy.require(taskService.actor(current).admin());
        team(current, bidId);
        var capabilities = capabilityService.listAll(current).stream()
                .collect(Collectors.toMap(CapabilityResponse::id, Function.identity()));
        var values = request.items().stream().map(item -> value(item, capabilities)).toList();
        factLogic.confirm(current.companyId(), bidId, values);
        return response(factLogic.rows(current.companyId(), bidId));
    }

    private List<BidAgent> team(CurrentUser current, UUID bidId) {
        var team = hubLogic.team(current.companyId(), bidId);
        if (team.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_hub", "Gói này chưa tạo Hub.");
        }
        return team;
    }

    private static FactValue value(FactRequest.Item item, Map<UUID, CapabilityResponse> capabilities) {
        if (item.capabilityId() != null) {
            var source = capabilities.get(item.capabilityId());
            if (source == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_capability",
                        "Có mục năng lực không còn trong kho. Tải lại trang.");
            }
            return new FactValue(source.id(), source.kind(), source.name(), source.detail(), source.amount(),
                    source.expiresOn());
        }
        if (item.kind() == null || item.name() == null || item.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "incomplete_fact", "Mục nhập tay cần loại và tên.");
        }
        var detail = item.detail() == null ? "" : item.detail().strip();
        return new FactValue(null, item.kind(), item.name().strip(), detail, item.amount(), item.expiresOn());
    }

    private static FactResponse response(List<BidFact> rows) {
        var header = rows.stream().filter(BidFact::isHeader).findFirst();
        var items = rows.stream()
                .filter(row -> !row.isHeader())
                .map(BidFact::value)
                .map(v -> new FactResponse.Item(
                        v.capabilityId(), v.kind(), v.name(), v.detail(), v.amount(), v.expiresOn()))
                .sorted((a, b) -> (a.kind() + a.name()).compareTo(b.kind() + b.name()))
                .toList();
        return new FactResponse(header.map(BidFact::getVersion).orElse(0),
                header.map(BidFact::getConfirmedAt).orElse(null), items);
    }
}
