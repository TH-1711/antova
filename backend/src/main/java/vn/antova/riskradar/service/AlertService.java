package vn.antova.riskradar.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.service.ScoreService;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.BidService;
import vn.antova.riskradar.dto.AlertPlan;
import vn.antova.riskradar.dto.AlertsResponse;
import vn.antova.riskradar.dto.CheckResult;
import vn.antova.riskradar.logic.AlertLogic;

/** Đọc dữ liệu để chạy mẫu kiểm. Không gọi AI: controller gọi, sau khi transaction ở đây đã đóng. */
@Service
@Transactional(readOnly = true)
public class AlertService {

    private final BidService bidService;
    private final ScoreService scoreService;
    private final FieldPackService fieldPackService;
    private final AlertLogic alertLogic;

    public AlertService(
            BidService bidService,
            ScoreService scoreService,
            FieldPackService fieldPackService,
            AlertLogic alertLogic) {
        this.bidService = bidService;
        this.scoreService = scoreService;
        this.fieldPackService = fieldPackService;
        this.alertLogic = alertLogic;
    }

    /** Chạy bản gói mới nhất của lĩnh vực gói thầu. Gói của công ty khác thì báo 404. */
    public AlertPlan plan(CurrentUser user, UUID bidId) {
        var tender = bidService.get(user, bidId).tender();
        var input = scoreService.confirmedInput(user, tender.id());
        var pack = fieldPackService.latest(user.companyId(), tender.category());
        return new AlertPlan(
                bidId, tender.id(), tender.category(), pack.version(), input.unconfirmed(),
                alertLogic.emptyReason(pack.checks(), input), pack.checks(),
                alertLogic.match(pack.checks(), input.requirements()), input.facts());
    }

    public AlertsResponse report(AlertPlan plan, List<CheckResult> results) {
        return alertLogic.report(plan, results);
    }
}
