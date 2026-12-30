package vn.antova.company.controller;

import jakarta.validation.Valid;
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
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.company.dto.CapabilityRequest;
import vn.antova.company.dto.CapabilityResponse;
import vn.antova.company.service.CapabilityService;

@RestController
@RequestMapping("/api/v1/capabilities")
public class CapabilityController {

    private final CapabilityService capabilityService;

    public CapabilityController(CapabilityService capabilityService) {
        this.capabilityService = capabilityService;
    }

    @GetMapping
    public DataResponse<List<CapabilityResponse>> list(
            @AuthenticationPrincipal Jwt jwt, @RequestParam String kind) {
        return new DataResponse<>(capabilityService.list(CurrentUser.from(jwt), kind));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<CapabilityResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam String kind,
            @Valid @RequestBody CapabilityRequest request) {
        return new DataResponse<>(capabilityService.create(CurrentUser.from(jwt), kind, request));
    }

    @PutMapping("/{id}")
    public DataResponse<CapabilityResponse> update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody CapabilityRequest request) {
        return new DataResponse<>(capabilityService.update(CurrentUser.from(jwt), id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        capabilityService.delete(CurrentUser.from(jwt), id);
    }
}
