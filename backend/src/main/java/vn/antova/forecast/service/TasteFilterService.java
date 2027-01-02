package vn.antova.forecast.service;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.dto.TasteProfileData;
import vn.antova.company.service.TasteProfileService;
import vn.antova.forecast.dto.RejectedTenderResponse;
import vn.antova.forecast.dto.TenderMatchResponse;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.logic.PreferenceLogic;
import vn.antova.forecast.logic.TasteFilterLogic;
import vn.antova.forecast.logic.TenderLogic;

@Service
@Transactional(readOnly = true)
public class TasteFilterService {

    private final TasteProfileService tasteProfileService;
    private final TasteFilterLogic tasteFilterLogic;
    private final TenderLogic tenderLogic;
    private final PreferenceLogic preferenceLogic;

    public TasteFilterService(
            TasteProfileService tasteProfileService, TasteFilterLogic tasteFilterLogic, TenderLogic tenderLogic,
            PreferenceLogic preferenceLogic) {
        this.tasteProfileService = tasteProfileService;
        this.tasteFilterLogic = tasteFilterLogic;
        this.tenderLogic = tenderLogic;
        this.preferenceLogic = preferenceLogic;
    }

    public TasteProfileData profile(UUID companyId) {
        return tasteProfileService.get(companyId);
    }

    /** Khẩu vị và lý do loại được thay trong cùng một transaction. */
    @Transactional
    public TasteProfileData save(UUID companyId, TasteProfileData data) {
        var saved = tasteProfileService.save(companyId, data);
        var rejected = tenderLogic.allRejected(tasteFilterLogic.criteria(saved));
        tasteFilterLogic.replaceRejections(companyId, saved, rejected);
        return saved;
    }

    /** Lý do tính từ khẩu vị hiện tại nên đúng cả với gói nạp sau lần lưu. */
    public Page<RejectedTenderResponse> rejected(
            UUID companyId, String keyword, String category, int page, int perPage) {
        var profile = profile(companyId);
        var criteria = tasteFilterLogic.criteria(profile);
        return tenderLogic.searchRejected(keyword, category, criteria, page, perPage)
                .map(tender -> toResponse(tender, profile));
    }

    public TenderMatchResponse match(UUID companyId, UUID tenderId) {
        var tender = tenderLogic.get(tenderId);
        return new TenderMatchResponse(
                tasteFilterLogic.reasons(profile(companyId), tender),
                preferenceLogic.adjust(preferenceLogic.votes(companyId), tender));
    }

    private RejectedTenderResponse toResponse(Tender t, TasteProfileData profile) {
        return new RejectedTenderResponse(
                t.getId(), t.getCode(), t.getName(), t.getInvestor(), t.getCategory(), t.getProvince(),
                t.getEstimatedPrice(), t.getClosingAt(), tasteFilterLogic.reasons(profile, t));
    }
}
