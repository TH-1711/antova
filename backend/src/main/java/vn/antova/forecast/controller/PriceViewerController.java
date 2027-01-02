package vn.antova.forecast.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.forecast.dto.PriceViewersRequest;
import vn.antova.forecast.service.PriceAccessService;

@RestController
@RequestMapping("/api/v1/bids/{bidId}/price-viewers")
public class PriceViewerController {

    private final PriceAccessService accessService;

    public PriceViewerController(PriceAccessService accessService) {
        this.accessService = accessService;
    }

    @GetMapping
    public DataResponse<List<UUID>> viewers(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(accessService.viewers(CurrentUser.from(jwt), bidId));
    }

    @PutMapping
    public DataResponse<List<UUID>> choose(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody PriceViewersRequest request) {
        return new DataResponse<>(accessService.choose(CurrentUser.from(jwt), bidId, request.userIds()));
    }
}
