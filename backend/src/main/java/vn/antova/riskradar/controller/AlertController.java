package vn.antova.riskradar.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.riskradar.dto.AlertPlan;
import vn.antova.riskradar.dto.AlertsResponse;
import vn.antova.riskradar.dto.CheckResult;
import vn.antova.riskradar.service.AlertService;

/** Chạy mẫu kiểm đã duyệt cho một gói đang dự thầu. Chỉ đọc: core chấm theo luật, không gọi mô hình. */
@RestController
@RequestMapping("/api/v1/dossiers/{bidId}/alerts")
public class AlertController {

    /** Số phép so tối đa một lần gọi, khớp giới hạn của ScoreRequest bên ai-service. */
    private static final int MAX_PER_CALL = 500;

    private final AlertService alertService;
    private final AiClient aiClient;

    public AlertController(AlertService alertService, AiClient aiClient) {
        this.alertService = alertService;
        this.aiClient = aiClient;
    }

    @GetMapping
    public DataResponse<AlertsResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        var plan = alertService.plan(CurrentUser.from(jwt), bidId);
        return new DataResponse<>(alertService.report(plan, score(plan)));
    }

    /** Không có gì để chấm thì không gọi ai-service. */
    private List<CheckResult> score(AlertPlan plan) {
        var sent = plan.thresholds();
        var results = new ArrayList<CheckResult>();
        for (int from = 0; from < sent.size(); from += MAX_PER_CALL) {
            var batch = sent.subList(from, Math.min(from + MAX_PER_CALL, sent.size()));
            aiClient.score(plan.tenderId().toString(), batch, plan.facts()).results().forEach(r -> results.add(
                    new CheckResult(r.requirementId(), r.status(), r.severity(), r.reason())));
        }
        return results;
    }
}
