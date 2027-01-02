package vn.antova.agents.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.agents.dto.FactRequest;
import vn.antova.agents.dto.FactResponse;
import vn.antova.agents.service.HubFactService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/hubs/{bidId}/facts")
public class HubFactController {

    private final HubFactService factService;

    public HubFactController(HubFactService factService) {
        this.factService = factService;
    }

    @GetMapping
    public DataResponse<FactResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(factService.get(CurrentUser.from(jwt), bidId));
    }

    @PutMapping
    public DataResponse<FactResponse> confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody FactRequest request) {
        return new DataResponse<>(factService.confirm(CurrentUser.from(jwt), bidId, request));
    }
}
