package vn.antova.aihub.service;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ScoreRequest;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.logic.ScoreLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.service.CapabilityService;

/** Chấm hồ sơ theo yêu cầu và năng lực của chính công ty đang đăng nhập. Không lưu kết quả. */
@Service
@Transactional(readOnly = true)
public class ScoreService {

    /** Backend chạy theo UTC, còn ngày hết hạn là ngày ở Việt Nam. */
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ExtractionService extractionService;
    private final CapabilityService capabilityService;
    private final ScoreLogic scoreLogic;

    public ScoreService(
            ExtractionService extractionService, CapabilityService capabilityService, ScoreLogic scoreLogic) {
        this.extractionService = extractionService;
        this.capabilityService = capabilityService;
        this.scoreLogic = scoreLogic;
    }

    public ScoreResponse score(CurrentUser user, ScoreRequest request) {
        return scoreLogic.score(
                request.dossierId(),
                request.requirementIds(),
                extractionService.latestRequirements(user, request.dossierId()),
                capabilityService.listAll(user),
                LocalDate.now(VIETNAM));
    }
}
