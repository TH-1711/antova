package vn.antova.riskradar.logic;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRunLogic;
import vn.antova.common.persistence.Explanations;
import vn.antova.common.web.ApiException;
import vn.antova.riskradar.dto.WarningData;
import vn.antova.riskradar.entity.LossCase;
import vn.antova.riskradar.entity.RiskScan;
import vn.antova.riskradar.entity.RiskSeverity;
import vn.antova.riskradar.entity.RiskWarning;
import vn.antova.riskradar.repo.LossCaseRepo;
import vn.antova.riskradar.repo.RiskScanRepo;
import vn.antova.riskradar.repo.RiskWarningRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class RiskScanLogic extends BidRunLogic<RiskScan> {

    private final RiskWarningRepo warningRepo;
    private final LossCaseRepo lossCaseRepo;

    public RiskScanLogic(RiskScanRepo scanRepo, RiskWarningRepo warningRepo, LossCaseRepo lossCaseRepo) {
        super(scanRepo);
        this.warningRepo = warningRepo;
        this.lossCaseRepo = lossCaseRepo;
    }

    /** Cảnh báo phải dẫn tới yêu cầu và ca trượt, nên thiếu một trong hai thì chưa quét được. */
    public RiskScan start(UUID companyId, UUID bidId, boolean hasRequirements, boolean hasLossCases) {
        if (!hasRequirements) {
            throw new ApiException(HttpStatus.CONFLICT, "no_requirements",
                    "Gói này chưa có yêu cầu nào. Mở gói thầu, bấm Trích yêu cầu rồi quay lại.");
        }
        if (!hasLossCases) {
            throw new ApiException(HttpStatus.CONFLICT, "no_loss_cases",
                    "Chưa có ca trượt nào liên quan tới gói này. Thêm một ca trượt rồi quét lại.");
        }
        return insert(new RiskScan(companyId, bidId, Instant.now()));
    }

    public void complete(UUID id, AiMode mode, List<WarningData> items) {
        var scan = findPending(id).orElse(null);
        if (scan == null) {
            return;
        }
        var titles = titlesOf(scan.getCompanyId(), items);
        if (!items.stream().allMatch(w -> hasSource(w) && titles.containsKey(w.lossCaseId()))) {
            scan.fail("AI trả cảnh báo thiếu căn cứ.");
            return;
        }
        warningRepo.saveAll(items.stream()
                .map(w -> new RiskWarning(id, w.title(), w.detail(), RiskSeverity.valueOf(w.severity()),
                        titles.get(w.lossCaseId()), w.page(), w.quote(), Explanations.fit(w.explanation(), id)))
                .toList());
        scan.complete(mode);
    }

    /** Lấy một lần cho nhiều lần quét, gom theo ID của lần quét, nặng nhất ở trên. */
    public Map<UUID, List<RiskWarning>> warningsOf(Collection<UUID> scanIds) {
        return warningRepo.findByRiskScanIdInOrderByPageNumberAscIdAsc(scanIds).stream()
                .sorted(Comparator.comparing(RiskWarning::getSeverity))
                .collect(Collectors.groupingBy(RiskWarning::getRiskScanId));
    }

    /** Khóa giữ dạng chuỗi như AI trả về. ID không phải UUID hay của công ty khác thì không có trong kết quả. */
    private Map<String, String> titlesOf(UUID companyId, List<WarningData> items) {
        var ids = items.stream().map(WarningData::lossCaseId).map(UUID::fromString).distinct().toList();
        return lossCaseRepo.findVisibleByIds(companyId, ids).stream()
                .collect(Collectors.toMap(c -> c.getId().toString(), LossCase::getTitle));
    }

    private static boolean hasSource(WarningData w) {
        return w.page() > 0 && w.quote() != null && !w.quote().isBlank();
    }
}
