package vn.antova.forecast.controller;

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
import vn.antova.forecast.dto.DeclineRequest;
import vn.antova.forecast.dto.TenderDecisionResponse;
import vn.antova.forecast.service.TenderDecisionService;

@RestController
@RequestMapping("/api/v1")
public class TenderDecisionController {

    private final TenderDecisionService decisionService;

    public TenderDecisionController(TenderDecisionService decisionService) {
        this.decisionService = decisionService;
    }

    /** Các gói công ty đang chọn NO GO. */
    @GetMapping("/no-go-tenders")
    public PageResponse<TenderDecisionResponse> declined(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        return PageResponse.from(decisionService.declined(CurrentUser.from(jwt), page, perPage));
    }

    /** Nhật ký của một gói, mới nhất trước. */
    @GetMapping("/tenders/{tenderId}/decisions")
    public DataResponse<List<TenderDecisionResponse>> history(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        return new DataResponse<>(decisionService.history(CurrentUser.from(jwt), tenderId));
    }

    @PostMapping("/tenders/{tenderId}/no-go")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<TenderDecisionResponse> decline(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId, @Valid @RequestBody DeclineRequest request) {
        return new DataResponse<>(decisionService.decline(CurrentUser.from(jwt), tenderId, request.reason()));
    }

    /** Bỏ NO GO. Nhật ký vẫn giữ dòng cũ. */
    @DeleteMapping("/tenders/{tenderId}/no-go")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void undoDecline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        decisionService.undoDecline(CurrentUser.from(jwt), tenderId);
    }
}
