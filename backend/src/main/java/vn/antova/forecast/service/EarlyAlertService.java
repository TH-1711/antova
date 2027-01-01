package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.service.TasteProfileService;
import vn.antova.forecast.dto.EarlyAlertResponse;
import vn.antova.forecast.entity.FieldPackItem;
import vn.antova.forecast.entity.ProcurementPlan;
import vn.antova.forecast.logic.EarlyAlertLogic;
import vn.antova.forecast.logic.TasteFilterLogic;

@Service
@Transactional(readOnly = true)
public class EarlyAlertService {

    private final EarlyAlertLogic earlyAlertLogic;
    private final TasteFilterLogic tasteFilterLogic;
    private final TasteProfileService tasteProfileService;

    public EarlyAlertService(
            EarlyAlertLogic earlyAlertLogic,
            TasteFilterLogic tasteFilterLogic,
            TasteProfileService tasteProfileService) {
        this.earlyAlertLogic = earlyAlertLogic;
        this.tasteFilterLogic = tasteFilterLogic;
        this.tasteProfileService = tasteProfileService;
    }

    public Page<EarlyAlertResponse> list(UUID companyId, int page, int perPage) {
        var criteria = tasteFilterLogic.criteria(tasteProfileService.get(companyId));
        var plans = earlyAlertLogic.upcoming(criteria, page, perPage);
        var preparations = earlyAlertLogic.preparations(plans.getContent());
        return plans.map(plan -> toResponse(plan, preparations.getOrDefault(plan.getCategory(), List.of())));
    }

    private static EarlyAlertResponse toResponse(ProcurementPlan p, List<FieldPackItem> items) {
        var preparations = items.stream()
                .map(item -> new EarlyAlertResponse.Preparation(item.getTask(), item.isSample()))
                .toList();
        return new EarlyAlertResponse(
                p.getId(), p.getPlanCode(), p.getName(), p.getInvestor(), p.getCategory(), p.getProvince(),
                p.getEstimatedPrice(), p.getExpectedMonth(), p.getSourceUrl(), p.isSample(), preparations);
    }
}
