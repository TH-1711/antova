package vn.antova.aihub.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.ExtractionResponse;
import vn.antova.aihub.service.ExtractionService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1")
public class ExtractionController {

    private final ExtractionService extractionService;

    public ExtractionController(ExtractionService extractionService) {
        this.extractionService = extractionService;
    }

    /** Trả 202 ngay, frontend hỏi lại theo Location cho tới khi status khác PENDING. */
    @PostMapping("/tenders/{tenderId}/extractions")
    public ResponseEntity<DataResponse<ExtractionResponse>> request(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        var extraction = extractionService.request(CurrentUser.from(jwt), tenderId);
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/extractions/" + extraction.id()))
                .body(new DataResponse<>(extraction));
    }

    @GetMapping("/tenders/{tenderId}/extractions")
    public DataResponse<List<ExtractionResponse>> list(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        var user = CurrentUser.from(jwt);
        // Giao diện theo dõi bằng đường này, nên hỏi ở đây cũng chạy lại việc bị bỏ dở.
        extractionService.resumeAbandoned(user, tenderId);
        return new DataResponse<>(extractionService.list(user, tenderId));
    }

    @GetMapping("/extractions/{id}")
    public DataResponse<ExtractionResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = CurrentUser.from(jwt);
        var extraction = extractionService.get(user, id);
        if (extraction.status().equals("PENDING")) {
            extractionService.resumeAbandoned(user, extraction.tenderId());
        }
        return new DataResponse<>(extraction);
    }
}
