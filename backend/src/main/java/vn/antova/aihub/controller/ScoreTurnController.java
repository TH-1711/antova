package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.ScoreTurnRequest;
import vn.antova.aihub.dto.ScoreTurnResponse;
import vn.antova.aihub.service.ScoreTurnService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1")
public class ScoreTurnController {

    private final ScoreTurnService turnService;

    public ScoreTurnController(ScoreTurnService turnService) {
        this.turnService = turnService;
    }

    /** Trả 202 ngay, frontend hỏi lại theo Location cho tới khi status khác PENDING. */
    @PostMapping("/bids/{bidId}/score-turns")
    public ResponseEntity<DataResponse<ScoreTurnResponse>> create(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody ScoreTurnRequest request) {
        var turn = turnService.create(CurrentUser.from(jwt), bidId, request.message());
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/score-turns/" + turn.id()))
                .body(new DataResponse<>(turn));
    }

    @GetMapping("/bids/{bidId}/score-turns")
    public DataResponse<List<ScoreTurnResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(turnService.list(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/score-turns/{id}")
    public DataResponse<ScoreTurnResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(turnService.get(CurrentUser.from(jwt), id));
    }
}
