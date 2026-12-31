package vn.antova.company.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.company.dto.CapabilityFactRequest;
import vn.antova.company.dto.CapabilityFactResponse;
import vn.antova.company.service.CapabilityFactService;

/** Chỉ số năng lực dùng để chấm, kèm minh chứng. */
@RestController
@RequestMapping("/api/v1/capabilities/facts")
public class CapabilityFactController {

    private final CapabilityFactService factService;

    public CapabilityFactController(CapabilityFactService factService) {
        this.factService = factService;
    }

    @GetMapping
    public DataResponse<List<CapabilityFactResponse>> list(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(factService.list(CurrentUser.from(jwt)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<CapabilityFactResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CapabilityFactRequest request) {
        return new DataResponse<>(factService.create(CurrentUser.from(jwt), request));
    }

    @PutMapping("/{id}")
    public DataResponse<CapabilityFactResponse> replace(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CapabilityFactRequest request) {
        return new DataResponse<>(factService.replace(CurrentUser.from(jwt), id, request));
    }

    @PostMapping("/{id}/confirmation")
    public DataResponse<CapabilityFactResponse> confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(factService.confirm(CurrentUser.from(jwt), id));
    }
}
