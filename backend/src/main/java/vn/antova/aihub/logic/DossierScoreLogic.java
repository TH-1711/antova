package vn.antova.aihub.logic;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.entity.DossierCheck;
import vn.antova.aihub.entity.DossierScore;
import vn.antova.aihub.repo.DossierCheckRepo;
import vn.antova.aihub.repo.DossierScoreRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DossierScoreLogic {

    private final DossierScoreRepo scoreRepo;
    private final DossierCheckRepo checkRepo;

    public DossierScoreLogic(DossierScoreRepo scoreRepo, DossierCheckRepo checkRepo) {
        this.scoreRepo = scoreRepo;
        this.checkRepo = checkRepo;
    }

    /** Thay toàn bộ lần chấm cũ. Người gọi phải khóa dòng bid trước, để hai lần chấm không chen nhau. */
    public void save(UUID companyId, UUID bidId, ScoreResponse response) {
        var score = scoreRepo.findByCompanyIdAndBidId(companyId, bidId)
                .orElseGet(() -> new DossierScore(companyId, bidId));
        score.record(response.conclusion(), Instant.now().truncatedTo(ChronoUnit.MICROS));
        scoreRepo.save(score);

        checkRepo.deleteOfBid(companyId, bidId);
        var checks = new ArrayList<DossierCheck>();
        for (var row : response.results()) {
            var check = new DossierCheck(companyId, bidId, checks.size(), row.requirementId());
            check.result(row.status(), row.severity(), row.reason(), row.page(), row.missingDocs());
            checks.add(check);
        }
        checkRepo.saveAll(checks);
    }

    public DossierScore get(UUID companyId, UUID bidId) {
        return scoreRepo.findByCompanyIdAndBidId(companyId, bidId)
                .orElseThrow(() -> ApiException.notFound("Hồ sơ này chưa được chấm."));
    }

    public List<DossierCheck> checks(UUID companyId, UUID bidId) {
        return checkRepo.findByCompanyIdAndBidIdOrderByPosition(companyId, bidId);
    }

    public boolean isScored(UUID companyId, UUID bidId) {
        return scoreRepo.existsByCompanyIdAndBidId(companyId, bidId);
    }
}
