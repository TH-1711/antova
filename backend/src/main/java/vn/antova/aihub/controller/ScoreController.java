package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.ScoreRequest;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.service.ScoreService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

/** Chấm trả kết quả ngay, không qua job: service đọc xong thì controller mới gọi ai-service, ngoài transaction. */
@RestController
@RequestMapping("/api/v1/score")
public class ScoreController {

    private final ScoreService scoreService;
    private final AiClient aiClient;

    public ScoreController(ScoreService scoreService, AiClient aiClient) {
        this.scoreService = scoreService;
        this.aiClient = aiClient;
    }

    @PostMapping
    public DataResponse<ScoreResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ScoreRequest request) {
        var input = scoreService.input(CurrentUser.from(jwt), request.dossierId());
        var result = aiClient.score(input.dossierId().toString(), input.requirements(), input.facts());
        var rows = result.results().stream()
                .map(r -> new ScoreResponse.Row(
                        r.requirementId(), r.status(), r.severity(), r.reason(), r.page(), r.missingDocs()))
                .toList();
        return new DataResponse<>(new ScoreResponse(result.dossierId(), rows, result.conclusion()));
    }
}
