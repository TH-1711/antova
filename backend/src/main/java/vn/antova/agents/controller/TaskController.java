package vn.antova.agents.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.agents.dto.TaskItemRequest;
import vn.antova.agents.dto.TaskPlanRequest;
import vn.antova.agents.service.TaskItemService;
import vn.antova.agents.dto.TaskRunResponse;
import vn.antova.agents.dto.TaskRequest;
import vn.antova.agents.dto.TaskResponse;
import vn.antova.agents.dto.TaskReviewRequest;
import vn.antova.agents.dto.TaskTextRequest;
import vn.antova.agents.service.TaskPlanService;
import vn.antova.agents.service.TaskService;
import vn.antova.agents.service.TaskWorkflowService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService taskService;
    private final TaskWorkflowService workflowService;
    private final TaskPlanService planService;
    private final TaskItemService itemService;

    public TaskController(
            TaskService taskService, TaskWorkflowService workflowService, TaskPlanService planService,
            TaskItemService itemService) {
        this.taskService = taskService;
        this.workflowService = workflowService;
        this.planService = planService;
        this.itemService = itemService;
    }

    @GetMapping
    public DataResponse<List<TaskResponse>> list(
            @AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) UUID bidId) {
        return new DataResponse<>(taskService.list(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/{id}")
    public DataResponse<TaskResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(taskService.get(CurrentUser.from(jwt), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<TaskResponse> propose(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TaskRequest request) {
        return new DataResponse<>(taskService.propose(CurrentUser.from(jwt), request));
    }

    @PostMapping("/proposals")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<List<TaskResponse>> plan(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TaskPlanRequest request) {
        return new DataResponse<>(planService.propose(CurrentUser.from(jwt), request.bidId()));
    }

    @PostMapping("/{id}/dispatches")
    public DataResponse<TaskResponse> dispatch(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(workflowService.dispatch(CurrentUser.from(jwt), id));
    }

    @PostMapping("/{id}/reviews")
    public DataResponse<TaskResponse> review(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody TaskReviewRequest request) {
        return new DataResponse<>(workflowService.review(CurrentUser.from(jwt), id, request));
    }

    @PostMapping("/{id}/messages")
    public DataResponse<TaskResponse> message(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody TaskTextRequest request) {
        return new DataResponse<>(workflowService.message(CurrentUser.from(jwt), id, request.content()));
    }

    @PostMapping("/{id}/results")
    public DataResponse<TaskResponse> submit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody TaskTextRequest request) {
        return new DataResponse<>(workflowService.submit(CurrentUser.from(jwt), id, request.content()));
    }

    @PostMapping("/{id}/runs")
    public DataResponse<TaskResponse> rerun(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(workflowService.rerun(CurrentUser.from(jwt), id));
    }

    @PatchMapping("/{id}")
    public DataResponse<TaskResponse> choose(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestBody TaskItemRequest request) {
        return new DataResponse<>(itemService.choose(CurrentUser.from(jwt), id, request));
    }

    @GetMapping("/{id}/runs")
    public DataResponse<List<TaskRunResponse>> runs(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(taskService.runs(CurrentUser.from(jwt), id));
    }

    @PostMapping("/{id}/cancellations")
    public DataResponse<TaskResponse> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(workflowService.cancel(CurrentUser.from(jwt), id));
    }
}
