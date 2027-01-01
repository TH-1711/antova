package vn.antova.aihub.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.DossierStageResponse;
import vn.antova.aihub.dto.SavedScoreResponse;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.entity.DossierCheck;
import vn.antova.aihub.logic.DossierScoreLogic;
import vn.antova.aihub.logic.DossierStageLogic;
import vn.antova.aihub.logic.ExtractionLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.DossierLockService;

/** Kết quả chấm và giai đoạn của hồ sơ. Hồ sơ là một gói đang dự thầu. */
@Service
@Transactional
public class DossierService {

    private final DossierScoreLogic scoreLogic;
    private final DossierStageLogic stageLogic;
    private final ExtractionLogic extractionLogic;
    private final BidService bidService;
    private final DossierLockService lockService;

    public DossierService(
            DossierScoreLogic scoreLogic,
            DossierStageLogic stageLogic,
            ExtractionLogic extractionLogic,
            BidService bidService,
            DossierLockService lockService) {
        this.scoreLogic = scoreLogic;
        this.stageLogic = stageLogic;
        this.extractionLogic = extractionLogic;
        this.bidService = bidService;
        this.lockService = lockService;
    }

    /**
     * Lưu lần chấm vào hồ sơ của gói. Đang có khóa hồ sơ thì 409.
     * Gói chưa dự thầu hoặc đã nộp thì không lưu, vẫn trả kết quả chấm.
     */
    public void save(CurrentUser user, UUID tenderId, ScoreResponse response) {
        bidService.lockByTender(user, tenderId).ifPresent(bid -> {
            lockService.requireUnlocked(user, bid.id());
            if (!bid.dossierLocked()) {
                scoreLogic.save(user.companyId(), bid.id(), response);
            }
        });
    }

    @Transactional(readOnly = true)
    public SavedScoreResponse score(CurrentUser user, UUID bidId) {
        var tender = bidService.get(user, bidId).tender();
        var score = scoreLogic.get(user.companyId(), bidId);
        var rows = scoreLogic.checks(user.companyId(), bidId).stream()
                .map(DossierService::toRow)
                .toList();
        return new SavedScoreResponse(tender.id().toString(), rows, score.getConclusion(), score.getScoredAt());
    }

    @Transactional(readOnly = true)
    public DossierStageResponse stage(CurrentUser user, UUID bidId) {
        var bid = bidService.get(user, bidId);
        var stage = stageLogic.stageOf(
                bid.dossierLocked(),
                bid.status().equals("PREPARING"),
                scoreLogic.isScored(user.companyId(), bidId),
                !extractionLogic.latestRequirements(user.companyId(), bid.tender().id()).isEmpty());
        return new DossierStageResponse(stage.name());
    }

    private static ScoreResponse.Row toRow(DossierCheck c) {
        return new ScoreResponse.Row(
                c.getRequirementId(), c.getStatus(), c.getSeverity(), c.getReason(), c.getPage(), c.getMissingDocs());
    }
}
