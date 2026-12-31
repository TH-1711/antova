package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.RequirementReviewRequest;
import vn.antova.aihub.service.RequirementService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/requirements")
public class RequirementController {

    private final RequirementService requirementService;

    public RequirementController(RequirementService requirementService) {
        this.requirementService = requirementService;
    }

    /** Xác nhận một yêu cầu, có thể kèm sửa tên, điều kiện và loại. */
    @PatchMapping("/{id}")
    public DataResponse<RequirementResponse> review(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody RequirementReviewRequest request) {
        return new DataResponse<>(requirementService.review(CurrentUser.from(jwt), id, request));
    }
}
