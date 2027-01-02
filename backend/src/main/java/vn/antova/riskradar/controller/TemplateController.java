package vn.antova.riskradar.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
import vn.antova.common.web.PageResponse;
import vn.antova.riskradar.dto.TemplateContent;
import vn.antova.riskradar.dto.TemplateCreateRequest;
import vn.antova.riskradar.dto.TemplateResponse;
import vn.antova.riskradar.dto.TemplateReviewRequest;
import vn.antova.riskradar.service.TemplateService;

/** Mẫu kiểm. Duyệt và bỏ duyệt (PATCH) chỉ dành cho quản trị viên, chặn ở SecurityConfig. */
@RestController
@RequestMapping("/api/v1/templates")
public class TemplateController {

    private final TemplateService templateService;

    public TemplateController(TemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    public PageResponse<TemplateResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Pattern(regexp = "|DRAFT|APPROVED|REJECTED") String status,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int perPage) {
        return PageResponse.from(templateService.list(CurrentUser.from(jwt), status, page, perPage));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<TemplateResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TemplateCreateRequest request) {
        return new DataResponse<>(templateService.create(CurrentUser.from(jwt), request));
    }

    @PutMapping("/{id}")
    public DataResponse<TemplateResponse> update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody TemplateContent content) {
        return new DataResponse<>(templateService.update(CurrentUser.from(jwt), id, content));
    }

    @PatchMapping("/{id}")
    public DataResponse<TemplateResponse> review(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody TemplateReviewRequest request) {
        return new DataResponse<>(templateService.review(CurrentUser.from(jwt), id, request));
    }
}
