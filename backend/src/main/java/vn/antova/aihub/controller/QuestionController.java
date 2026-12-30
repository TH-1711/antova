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
import vn.antova.aihub.dto.QuestionRequest;
import vn.antova.aihub.dto.QuestionResponse;
import vn.antova.aihub.service.QuestionService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    /** Trả 202 ngay, frontend hỏi lại theo Location cho tới khi status khác PENDING. */
    @PostMapping("/bids/{bidId}/questions")
    public ResponseEntity<DataResponse<QuestionResponse>> ask(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId, @Valid @RequestBody QuestionRequest request) {
        var question = questionService.ask(CurrentUser.from(jwt), bidId, request.text());
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/questions/" + question.id()))
                .body(new DataResponse<>(question));
    }

    @GetMapping("/bids/{bidId}/questions")
    public DataResponse<List<QuestionResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(questionService.list(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/questions/{id}")
    public DataResponse<QuestionResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(questionService.get(CurrentUser.from(jwt), id));
    }
}
