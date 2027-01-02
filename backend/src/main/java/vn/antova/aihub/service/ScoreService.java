package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ConfirmedInput;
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
        return new ScoreInput(tenderId, requirements, confirmedFacts(user));
    }

    /** Như input khi chấm thật, kèm căn cứ của từng yêu cầu, cho mẫu kiểm của Radar Rủi Ro. */
    public ConfirmedInput confirmedInput(CurrentUser user, UUID tenderId) {
        var extracted = extractionLogic.latestExtracted(user.companyId(), tenderId);
        var requirements = extracted.stream()
                .filter(r -> r.isConfirmed() && r.isUsable())
                .map(ScoreService::toConfirmed)
                .toList();
        var unconfirmed = (int) extracted.stream().filter(r -> !r.isConfirmed()).count();
        return new ConfirmedInput(requirements, unconfirmed, confirmedFacts(user));
    }

    private List<ScoreInput.Fact> confirmedFacts(CurrentUser user) {
        return factService.list(user).stream()
                .filter(CapabilityFactResponse::confirmed)
                .map(f -> new ScoreInput.Fact(f.field(), f.value(), f.unit(), f.expiresOn(), f.missingDocs()))
                .toList();
    }

    /** Điều kiện người dùng đã sửa thì bỏ cả phép so, số và đơn vị. */
    private static ConfirmedInput.Item toConfirmed(Requirement r) {
        var current = r.isThresholdCurrent();
        return new ConfirmedInput.Item(
                r.getId(), r.getName(), r.getPageNumber(), r.getQuote(), r.getSeverity(), r.getMetric(),
                r.getRequirementGroup(), current ? r.getOp() : null, current ? r.getThresholdValue() : null,
                current ? r.getThresholdUnit() : null);
    }

    private static ScoreInput.Threshold toThreshold(Requirement r) {
        var current = r.isThresholdCurrent();
        return new ScoreInput.Threshold(
                r.getId(), r.getMetric(), current ? r.getOp() : null, current ? r.getThresholdValue() : null,
                r.getThresholdUnit(), r.getPageNumber(), r.getSeverity());
    }
}
