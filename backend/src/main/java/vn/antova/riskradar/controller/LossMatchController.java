package vn.antova.riskradar.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.riskradar.dto.LossMatchResponse;
import vn.antova.riskradar.service.LossCaseService;

/** Theo gói thầu chứ không theo gói dự thầu, vì màn đánh giá xem trước khi công ty quyết định tham gia. */
@RestController
@RequestMapping("/api/v1/tenders/{tenderId}/loss-matches")
public class LossMatchController {

    private final LossCaseService lossCaseService;

    public LossMatchController(LossCaseService lossCaseService) {
        this.lossCaseService = lossCaseService;
    }

    /** Tối đa 30 ca, nên không phân trang. */
    @GetMapping
    public DataResponse<List<LossMatchResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID tenderId) {
        return new DataResponse<>(lossCaseService.matches(CurrentUser.from(jwt), tenderId));
    }
}
