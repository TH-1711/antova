package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.DraftRequest;
import vn.antova.aihub.dto.DraftResponse;
import vn.antova.aihub.dto.DraftReviewRequest;
import vn.antova.aihub.service.DraftService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1")
public class DraftController {

    private final DraftService draftService;

    public DraftController(DraftService draftService) {
        this.draftService = draftService;
    }

    /** Trả 202 ngay, frontend hỏi lại theo Location cho tới khi status khác PENDING. */
    @PostMapping("/bids/{bidId}/drafts")
    public ResponseEntity<DataResponse<DraftResponse>> request(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, @Valid @RequestBody DraftRequest request) {
        var draft = draftService.request(CurrentUser.from(jwt), bidId, request.kind());
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/drafts/" + draft.id()))
                .body(new DataResponse<>(draft));
    }

    @GetMapping("/bids/{bidId}/drafts")
    public DataResponse<List<DraftResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(draftService.list(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/drafts/{id}")
    public DataResponse<DraftResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(draftService.get(CurrentUser.from(jwt), id));
    }

    @PatchMapping("/drafts/{id}")
    public DataResponse<DraftResponse> review(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody DraftReviewRequest request) {
        return new DataResponse<>(draftService.review(CurrentUser.from(jwt), id, request));
    }
}
