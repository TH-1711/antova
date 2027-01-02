package vn.antova.agents.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.agents.dto.AgentRequest;
import vn.antova.agents.dto.AgentResponse;
import vn.antova.agents.service.AgentService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @GetMapping
    public DataResponse<List<AgentResponse>> list(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(agentService.list(CurrentUser.from(jwt)));
    }

    @PutMapping("/{departmentId}")
    public DataResponse<AgentResponse> update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID departmentId,
            @Valid @RequestBody AgentRequest request) {
        return new DataResponse<>(agentService.update(CurrentUser.from(jwt), departmentId, request));
    }
}
