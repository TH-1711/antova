package vn.antova.forecast.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.common.web.PageResponse;
import vn.antova.forecast.dto.AcceptedTenderResponse;
import vn.antova.forecast.dto.RejectedTenderResponse;
import vn.antova.forecast.dto.TenderMatchResponse;
import vn.antova.forecast.dto.TenderResponse;
import vn.antova.forecast.service.TasteFilterService;
import vn.antova.forecast.service.TenderService;

@RestController
@RequestMapping("/api/v1/tenders")
public class TenderController {

    private final TenderService tenderService;
    private final TasteFilterService tasteFilterService;

    public TenderController(TenderService tenderService, TasteFilterService tasteFilterService) {
        this.tenderService = tenderService;
        this.tasteFilterService = tasteFilterService;
    }

    @GetMapping
    public PageResponse<AcceptedTenderResponse> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") @Size(max = 200) String q,
            @RequestParam(defaultValue = "") @Size(max = 50) String category,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        var companyId = CurrentUser.from(jwt).companyId();
        return PageResponse.from(tenderService.search(companyId, q, category, page, perPage));
    }

    @GetMapping("/rejected")
    public PageResponse<RejectedTenderResponse> rejected(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") @Size(max = 200) String q,
            @RequestParam(defaultValue = "") @Size(max = 50) String category,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        var companyId = CurrentUser.from(jwt).companyId();
        return PageResponse.from(tasteFilterService.rejected(companyId, q, category, page, perPage));
    }

    @GetMapping("/{id}")
    public DataResponse<TenderResponse> get(@PathVariable UUID id) {
        return new DataResponse<>(tenderService.get(id));
    }

    @GetMapping("/{id}/match")
    public DataResponse<TenderMatchResponse> match(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(tasteFilterService.match(CurrentUser.from(jwt).companyId(), id));
    }
}
