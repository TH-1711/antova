package vn.antova.aihub.controller;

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
import vn.antova.aihub.dto.DocumentPageResponse;
import vn.antova.aihub.dto.DocumentRequest;
import vn.antova.aihub.dto.DocumentResponse;
import vn.antova.aihub.service.DocumentService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

/** HSMT dạng chữ của gói thầu. Mỗi công ty một bản, PUT thay cả bản cũ. */
@RestController
@RequestMapping("/api/v1/tenders/{tenderId}/document")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    public DataResponse<DocumentResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        return new DataResponse<>(documentService.get(CurrentUser.from(jwt), tenderId));
    }

    @GetMapping("/pages/{page}")
    public DataResponse<DocumentPageResponse> page(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId, @PathVariable int page) {
        return new DataResponse<>(documentService.page(CurrentUser.from(jwt), tenderId, page));
    }

    @PutMapping
    public DataResponse<DocumentResponse> replace(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tenderId,
            @Valid @RequestBody DocumentRequest request) {
        return new DataResponse<>(documentService.replace(CurrentUser.from(jwt), tenderId, request.content()));
    }
}
