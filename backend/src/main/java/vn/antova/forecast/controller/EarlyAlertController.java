package vn.antova.forecast.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.PageResponse;
import vn.antova.forecast.dto.EarlyAlertResponse;
import vn.antova.forecast.service.EarlyAlertService;

@RestController
@RequestMapping("/api/v1/early-alerts")
public class EarlyAlertController {

    private final EarlyAlertService earlyAlertService;

    public EarlyAlertController(EarlyAlertService earlyAlertService) {
        this.earlyAlertService = earlyAlertService;
    }

    @GetMapping
    public PageResponse<EarlyAlertResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        var companyId = CurrentUser.from(jwt).companyId();
        return PageResponse.from(earlyAlertService.list(companyId, page, perPage));
    }
}
