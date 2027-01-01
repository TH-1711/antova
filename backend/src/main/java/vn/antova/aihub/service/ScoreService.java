package vn.antova.aihub.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ScoreInput;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.logic.ExtractionLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.dto.CapabilityFactResponse;
import vn.antova.company.service.CapabilityFactService;
import vn.antova.forecast.service.TenderService;

/** Đọc dữ liệu để chấm. Không gọi AI: controller gọi, sau khi transaction ở đây đã đóng. */
@Service
@Transactional(readOnly = true)
public class ScoreService {

    private final ExtractionLogic extractionLogic;
    private final TenderService tenderService;
    private final CapabilityFactService factService;

    public ScoreService(
            ExtractionLogic extractionLogic, TenderService tenderService, CapabilityFactService factService) {
        this.extractionLogic = extractionLogic;
        this.tenderService = tenderService;
        this.factService = factService;
    }

    /** Chấm thật chỉ lấy câu đã xác nhận. Chấm sơ bộ lấy mọi câu làm căn cứ được. */
    public ScoreInput input(CurrentUser user, UUID tenderId, boolean preliminary) {
        tenderService.get(tenderId);
        var requirements = extractionLogic.latestRequirements(user.companyId(), tenderId).stream()
                .filter(r -> preliminary || r.isConfirmed())
                .map(ScoreService::toThreshold)
                .toList();
        var facts = factService.list(user).stream()
                .filter(CapabilityFactResponse::confirmed)
                .map(f -> new ScoreInput.Fact(f.field(), f.value(), f.unit(), f.expiresOn(), f.missingDocs()))
                .toList();
        return new ScoreInput(tenderId, requirements, facts);
    }

    private static ScoreInput.Threshold toThreshold(Requirement r) {
        var current = r.isThresholdCurrent();
        return new ScoreInput.Threshold(
                r.getId(), r.getMetric(), current ? r.getOp() : null, current ? r.getThresholdValue() : null,
                r.getThresholdUnit(), r.getPageNumber(), r.getSeverity());
    }
}
