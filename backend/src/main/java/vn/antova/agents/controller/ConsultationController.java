package vn.antova.agents.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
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
import vn.antova.agents.dto.ConsultationDraft;
import vn.antova.agents.dto.ConsultationRequest;
import vn.antova.agents.dto.ConsultationResponse;
import vn.antova.agents.service.ConsultationService;
import vn.antova.agents.service.ConsultationSourceService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

/** Người hỏi cần câu trả lời ngay, nên controller gọi AI và chờ, ngoài transaction. */
@RestController
@RequestMapping("/api/v1/consultations")
public class ConsultationController {

    private final ConsultationService consultationService;
    private final ConsultationSourceService sourceService;
    private final AiClient aiClient;

    public ConsultationController(ConsultationService consultationService,
            ConsultationSourceService sourceService, AiClient aiClient) {
        this.consultationService = consultationService;
        this.sourceService = sourceService;
        this.aiClient = aiClient;
    }

    @GetMapping
    public DataResponse<List<ConsultationResponse>> mine(
            @AuthenticationPrincipal Jwt jwt, @RequestParam UUID departmentId) {
        return new DataResponse<>(consultationService.mine(CurrentUser.from(jwt), departmentId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<ConsultationResponse> ask(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ConsultationRequest request) {
        var current = CurrentUser.from(jwt);
        var draft = sourceService.prepare(current, request);
        // Không có gì được phép đọc thì không gọi AI.
        if (draft.input().documents().isEmpty()) {
            return new DataResponse<>(
                    consultationService.record(current, request, draft, null, List.of(), null));
        }
        var result = aiClient.consult(draft.input());
        return new DataResponse<>(consultationService.record(current, request, draft,
                result.found() ? result.answer() : null, cited(draft, result), result.mode().name()));
    }

    /** Nguồn không nằm trong số đã gửi đi thì bỏ. */
    private static List<ConsultationResponse.Citation> cited(
            ConsultationDraft draft, AiClient.ConsultResult result) {
        return result.citations().stream()
                .map(c -> {
                    var source = draft.sources().get(c.documentId());
                    return source == null ? null : new ConsultationResponse.Citation(
                            source.title(), source.version(), source.expiresOn(), c.quote());
                })
                .filter(Objects::nonNull)
                .toList();
    }
}
