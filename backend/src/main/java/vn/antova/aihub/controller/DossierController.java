package vn.antova.aihub.controller;

import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.DossierStageResponse;
import vn.antova.aihub.dto.ExtractionProgressResponse;
import vn.antova.aihub.dto.SavedScoreResponse;
import vn.antova.aihub.service.DossierService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/bids/{bidId}")
public class DossierController {

    private final DossierService dossierService;

    public DossierController(DossierService dossierService) {
        this.dossierService = dossierService;
    }

    @GetMapping("/score")
    public DataResponse<SavedScoreResponse> score(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(dossierService.score(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/status")
    public DataResponse<ExtractionProgressResponse> status(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(dossierService.status(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/stage")
    public DataResponse<DossierStageResponse> stage(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(dossierService.stage(CurrentUser.from(jwt), bidId));
    }
}
