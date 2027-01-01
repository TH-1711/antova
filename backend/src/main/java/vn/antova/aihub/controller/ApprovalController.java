package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.ApprovalRequest;
import vn.antova.aihub.dto.ApprovalResponse;
import vn.antova.aihub.service.ApprovalService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

/** Duyệt cổng 2, 3 và 4. Quyền ADMIN được chặn ở SecurityConfig. */
@RestController
@RequestMapping("/api/v1/approvals")
public class ApprovalController {

    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @GetMapping
    public DataResponse<List<ApprovalResponse>> list(@AuthenticationPrincipal Jwt jwt, @RequestParam UUID bidId) {
        return new DataResponse<>(approvalService.list(CurrentUser.from(jwt), bidId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<ApprovalResponse> approve(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ApprovalRequest request) {
        return new DataResponse<>(approvalService.approve(CurrentUser.from(jwt), request));
    }
}
