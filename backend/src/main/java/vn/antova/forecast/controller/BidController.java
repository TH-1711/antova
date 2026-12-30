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
import org.springframework.web.bind.annotation.PatchMapping;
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
import vn.antova.forecast.dto.BidResponse;
import vn.antova.forecast.dto.BidStatusRequest;
import vn.antova.forecast.service.BidService;

@RestController
@RequestMapping("/api/v1")
public class BidController {

    private final BidService bidService;

    public BidController(BidService bidService) {
        this.bidService = bidService;
    }

    @GetMapping("/bids")
    public PageResponse<BidResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        return PageResponse.from(bidService.list(CurrentUser.from(jwt), status, page, perPage));
    }

    @GetMapping("/bids/{id}")
    public DataResponse<BidResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return new DataResponse<>(bidService.get(CurrentUser.from(jwt), id));
    }

    @GetMapping("/tenders/{tenderId}/bids")
    public DataResponse<List<BidResponse>> listByTender(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        return new DataResponse<>(bidService.listByTender(CurrentUser.from(jwt), tenderId));
    }

    @PostMapping("/tenders/{tenderId}/bids")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<BidResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        return new DataResponse<>(bidService.create(CurrentUser.from(jwt), tenderId));
    }

    @PatchMapping("/bids/{id}")
    public DataResponse<BidResponse> move(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody BidStatusRequest request) {
        return new DataResponse<>(bidService.move(CurrentUser.from(jwt), id, request.status()));
    }

    @DeleteMapping("/bids/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        bidService.delete(CurrentUser.from(jwt), id);
    }
}
