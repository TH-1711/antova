package vn.antova.agents.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.agents.dto.DocumentRequest;
import vn.antova.agents.dto.DocumentResponse;
import vn.antova.agents.service.KnowledgeService;
import vn.antova.common.web.DataResponse;
import vn.antova.common.security.CurrentUser;

@RestController
@RequestMapping("/api/v1")
public class KnowledgeController {

    private final KnowledgeService KnowledgeService;

    public KnowledgeController(KnowledgeService KnowledgeService) {
        this.KnowledgeService = KnowledgeService;
    }

    @GetMapping("/departments/{departmentId}/documents")
    public DataResponse<List<DocumentResponse>> list(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID departmentId) {
        return new DataResponse<>(KnowledgeService.list(CurrentUser.from(jwt), departmentId));
    }

    @PostMapping("/departments/{departmentId}/documents")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<DocumentResponse> add(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID departmentId,
            @Valid @RequestBody DocumentRequest request) {
        return new DataResponse<>(KnowledgeService.add(CurrentUser.from(jwt), departmentId, request));
    }

    @PostMapping("/department-documents/{id}/approvals")
    public DataResponse<DocumentResponse> approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(KnowledgeService.approve(CurrentUser.from(jwt), id));
    }

    @PostMapping("/department-documents/{id}/retirements")
    public DataResponse<DocumentResponse> retire(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(KnowledgeService.retire(CurrentUser.from(jwt), id));
    }
}
