package vn.antova.aihub.logic;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.repo.ExtractionRepo;
import vn.antova.aihub.repo.RequirementRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ExtractionLogic {

    /** Quá thời gian này coi như job đã chết (ví dụ backend tắt giữa chừng), cho phép chạy lại. */
    private static final Duration STALE_AFTER = Duration.ofMinutes(5);

    private final ExtractionRepo extractionRepo;
    private final RequirementRepo requirementRepo;

    public ExtractionLogic(ExtractionRepo extractionRepo, RequirementRepo requirementRepo) {
        this.extractionRepo = extractionRepo;
        this.requirementRepo = requirementRepo;
    }

    /** Lần trích đang chạy của công ty cho gói này, để bấm hai lần không gọi AI hai lần. */
    public Optional<Extraction> findRunning(UUID companyId, UUID tenderId) {
        return extractionRepo.findFirstByCompanyIdAndTenderIdAndStatusAndCreatedAtAfter(
                companyId, tenderId, ExtractionStatus.PENDING, Instant.now().minus(STALE_AFTER));
    }

    public Extraction start(UUID companyId, UUID tenderId) {
        return extractionRepo.save(new Extraction(companyId, tenderId, Instant.now()));
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
    public Extraction get(UUID companyId, UUID id) {
        return extractionRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy lần trích yêu cầu."));
    }

    public List<Extraction> list(UUID companyId, UUID tenderId) {
        return extractionRepo.findTop20ByCompanyIdAndTenderIdOrderByCreatedAtDesc(companyId, tenderId);
    }

    public List<Requirement> requirementsOf(UUID extractionId) {
        return requirementRepo.findByExtractionIdOrderByPageNumberAscNameAsc(extractionId);
    }

    /** Chỉ giữ yêu cầu có đủ số trang và câu trích. Có câu nào thiếu căn cứ thì cả lần trích là lỗi. */
    public void complete(UUID extractionId, List<RequirementData> items) {
        var extraction = byId(extractionId);
        if (extraction.getStatus() != ExtractionStatus.PENDING) {
            return;
        }
        if (!items.stream().allMatch(ExtractionLogic::hasSource)) {
            extraction.finish(ExtractionStatus.FAILED);
            return;
        }
        requirementRepo.saveAll(items.stream()
                .map(r -> new Requirement(extractionId, r.name(), r.condition(), r.page(), r.quote(), r.severity()))
                .toList());
        extraction.finish(ExtractionStatus.DONE);
    }

    public void fail(UUID extractionId) {
        byId(extractionId).finish(ExtractionStatus.FAILED);
    }

    static boolean hasSource(RequirementData r) {
        return r.page() > 0 && r.quote() != null && !r.quote().isBlank();
    }

    private Extraction byId(UUID id) {
        return extractionRepo.findById(id)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy lần trích yêu cầu."));
    }
}
