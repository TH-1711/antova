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
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/score")
public class ScoreController {

    private final ScoreService scoreService;

    public ScoreController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    /** Chấm ngay bằng quy tắc, không gọi AI. */
    @PostMapping
    public DataResponse<ScoreResponse> score(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ScoreRequest request) {
        return new DataResponse<>(scoreService.score(CurrentUser.from(jwt), request));
    }
}
