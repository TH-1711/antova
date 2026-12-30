package vn.antova.riskradar.controller;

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
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.riskradar.dto.RiskScanResponse;
import vn.antova.riskradar.service.RiskScanService;

@RestController
@RequestMapping("/api/v1")
public class RiskScanController {

    private final RiskScanService riskScanService;

    public RiskScanController(RiskScanService riskScanService) {
        this.riskScanService = riskScanService;
    }

    /** Trả 202 ngay, frontend hỏi lại theo Location cho tới khi status khác PENDING. */
    @PostMapping("/bids/{bidId}/risk-scans")
    public ResponseEntity<DataResponse<RiskScanResponse>> request(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        var scan = riskScanService.request(CurrentUser.from(jwt), bidId);
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/risk-scans/" + scan.id()))
                .body(new DataResponse<>(scan));
    }

    @GetMapping("/bids/{bidId}/risk-scans")
    public DataResponse<List<RiskScanResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(riskScanService.list(CurrentUser.from(jwt), bidId));
    }

    @GetMapping("/risk-scans/{id}")
    public DataResponse<RiskScanResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(riskScanService.get(CurrentUser.from(jwt), id));
    }
}
