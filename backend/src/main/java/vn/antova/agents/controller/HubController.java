package vn.antova.agents.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.agents.dto.AgentRequest;
import vn.antova.agents.dto.HubRequest;
import vn.antova.agents.dto.HubResponse;
import vn.antova.agents.dto.HubSummaryResponse;
import vn.antova.agents.dto.TeamTemplateResponse;
import vn.antova.agents.dto.BatchRequest;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.dto.UnclaimedRequest;
import vn.antova.agents.dto.UnclaimedResponse;
import vn.antova.agents.service.HubService;
import vn.antova.agents.service.HubUnclaimedService;
import vn.antova.agents.service.TaskBatchService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.common.web.PageResponse;

@RestController
@RequestMapping("/api/v1/hubs")
public class HubController {

    private final HubService hubService;
    private final TaskBatchService batchService;
    private final HubUnclaimedService unclaimedService;

    public HubController(
            HubService hubService, TaskBatchService batchService, HubUnclaimedService unclaimedService) {
        this.hubService = hubService;
        this.batchService = batchService;
        this.unclaimedService = unclaimedService;
    }

    @PostMapping("/{bidId}/dispatches")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DataResponse<List<TaskResponse>> dispatch(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody BatchRequest request) {
        return new DataResponse<>(batchService.dispatch(CurrentUser.from(jwt), bidId, request.taskIds()));
    }

    @GetMapping("/{bidId}/unclaimed")
    public DataResponse<List<UnclaimedResponse>> unclaimed(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(unclaimedService.list(CurrentUser.from(jwt), bidId));
    }

    @PostMapping("/{bidId}/unclaimed-tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<TaskResponse> assign(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody UnclaimedRequest request) {
        return new DataResponse<>(unclaimedService.assign(CurrentUser.from(jwt), bidId, request));
    }

    @GetMapping
    public PageResponse<HubSummaryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        return PageResponse.from(hubService.list(CurrentUser.from(jwt), page, perPage));
    }

    @GetMapping("/templates")
    public DataResponse<List<TeamTemplateResponse>> templates() {
        return new DataResponse<>(hubService.templates());
    }

    @GetMapping("/{bidId}")
    public DataResponse<HubResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(hubService.get(CurrentUser.from(jwt), bidId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<HubResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HubRequest request) {
        return new DataResponse<>(hubService.create(CurrentUser.from(jwt), request));
    }

    @PutMapping("/{bidId}/agents/{departmentId}")
    public DataResponse<HubResponse> update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @PathVariable UUID departmentId, @Valid @RequestBody AgentRequest request) {
        return new DataResponse<>(hubService.update(CurrentUser.from(jwt), bidId, departmentId, request));
    }

    @DeleteMapping("/{bidId}/agents/{departmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @PathVariable UUID departmentId) {
        hubService.remove(CurrentUser.from(jwt), bidId, departmentId);
    }
}
