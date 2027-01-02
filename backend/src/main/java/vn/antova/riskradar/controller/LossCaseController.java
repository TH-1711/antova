package vn.antova.riskradar.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.common.web.PageResponse;
import vn.antova.riskradar.dto.LossCaseCount;
import vn.antova.riskradar.dto.LossCaseRequest;
import vn.antova.riskradar.dto.LossCaseResponse;
import vn.antova.riskradar.service.LossCaseService;

@RestController
@RequestMapping("/api/v1/loss-cases")
public class LossCaseController {

    private final LossCaseService lossCaseService;

    public LossCaseController(LossCaseService lossCaseService) {
        this.lossCaseService = lossCaseService;
    }

    @GetMapping
    public PageResponse<LossCaseResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID bidId,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int perPage) {
        return PageResponse.from(lossCaseService.list(CurrentUser.from(jwt), bidId, page, perPage));
    }

    /** Mỗi lĩnh vực một dòng, nên danh sách ngắn và không phân trang. */
    @GetMapping("/counts")
    public DataResponse<List<LossCaseCount>> counts(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(lossCaseService.counts(CurrentUser.from(jwt)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<LossCaseResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LossCaseRequest request) {
        return new DataResponse<>(lossCaseService.create(CurrentUser.from(jwt), request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        lossCaseService.delete(CurrentUser.from(jwt), id);
    }
}
