package vn.antova.company.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.dto.TasteProfileData;
import vn.antova.company.entity.TasteProfile;
import vn.antova.company.logic.TasteProfileLogic;

@Service
@Transactional
public class TasteProfileService {

    private final TasteProfileLogic tasteProfileLogic;

    public TasteProfileService(TasteProfileLogic tasteProfileLogic) {
        this.tasteProfileLogic = tasteProfileLogic;
    }

    /** Công ty chưa khai thì trả khẩu vị rỗng. */
    @Transactional(readOnly = true)
    public TasteProfileData get(UUID companyId) {
        return tasteProfileLogic.find(companyId)
                .map(TasteProfileService::toResponse)
                .orElseGet(TasteProfileData::empty);
    }

    public TasteProfileData save(UUID companyId, TasteProfileData data) {
        return toResponse(tasteProfileLogic.save(companyId, data));
    }

    private static TasteProfileData toResponse(TasteProfile p) {
        return new TasteProfileData(p.getCategories(), p.getProvinces(), p.getMinPrice(), p.getMaxPrice());
    }
}
