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
import vn.antova.aihub.service.DossierService;
import vn.antova.aihub.service.ScoreService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

/** Chấm trả kết quả ngay, không qua job: service đọc xong thì controller mới gọi ai-service, ngoài transaction. */
@RestController
@RequestMapping("/api/v1/score")
public class ScoreController {

    private final ScoreService scoreService;
    private final DossierService dossierService;
    private final AiClient aiClient;

    public ScoreController(ScoreService scoreService, DossierService dossierService, AiClient aiClient) {
        this.scoreService = scoreService;
        this.dossierService = dossierService;
        this.aiClient = aiClient;
    }

    @PostMapping
    public DataResponse<ScoreResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ScoreRequest request) {
        var user = CurrentUser.from(jwt);
        var input = scoreService.input(user, request.dossierId(), request.isPreliminary());
        var result = aiClient.score(input.dossierId().toString(), input.requirements(), input.facts());
        var rows = result.results().stream()
                .map(r -> new ScoreResponse.Row(
                        r.requirementId(), r.status(), r.severity(), r.reason(), r.page(), r.missingDocs()))
                .toList();
        var response = new ScoreResponse(result.dossierId(), rows, result.conclusion());
        // Chấm sơ bộ không lưu. Chưa xác nhận yêu cầu nào thì chưa có phép kiểm, không tính là đã chấm.
        if (!request.isPreliminary() && !input.requirements().isEmpty()) {
            dossierService.save(user, request.dossierId(), response);
        }
        return new DataResponse<>(response);
    }
}
