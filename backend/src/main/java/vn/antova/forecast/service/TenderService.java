package vn.antova.forecast.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.service.TasteProfileService;
import vn.antova.forecast.dto.TenderResponse;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.logic.TasteFilterLogic;
import vn.antova.forecast.logic.TenderLogic;

@Service
@Transactional(readOnly = true)
public class TenderService {

    private final TenderLogic tenderLogic;
    private final TasteFilterLogic tasteFilterLogic;
    private final TasteProfileService tasteProfileService;

    public TenderService(
            TenderLogic tenderLogic, TasteFilterLogic tasteFilterLogic, TasteProfileService tasteProfileService) {
        this.tenderLogic = tenderLogic;
        this.tasteFilterLogic = tasteFilterLogic;
        this.tasteProfileService = tasteProfileService;
    }

    /** Chỉ những gói qua được lọc cứng theo khẩu vị của công ty. */
    public Page<TenderResponse> search(UUID companyId, String keyword, String category, int page, int perPage) {
        var criteria = tasteFilterLogic.criteria(tasteProfileService.get(companyId));
        return tenderLogic.searchAccepted(keyword, category, criteria, page, perPage)
                .map(TenderService::toResponse);
    }

    public TenderResponse get(UUID id) {
        return toResponse(tenderLogic.get(id));
    }

    /** Lấy nhiều gói một lần, gom theo ID. */
    public Map<UUID, TenderResponse> getAll(Collection<UUID> ids) {
        return tenderLogic.getAll(ids).stream().collect(Collectors.toMap(Tender::getId, TenderService::toResponse));
    }

    private static TenderResponse toResponse(Tender t) {
        return new TenderResponse(
                t.getId(), t.getCode(), t.getName(), t.getInvestor(), t.getCategory(), t.getProvince(),
                t.getEstimatedPrice(), t.getClosingAt());
    }
}
