package vn.antova.aihub.logic;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ExtractionOutcome;
import vn.antova.aihub.dto.PreviousReading;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.repo.ExtractionRepo;
import vn.antova.aihub.repo.RequirementRepo;
import vn.antova.common.persistence.AiMode;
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
        return extractionRepo.findFirstByCompanyIdAndTenderIdAndStatusAndUpdatedAtAfter(
                companyId, tenderId, ExtractionStatus.PENDING, Instant.now().minus(STALE_AFTER));
    }

    /** Lần trích không kèm HSMT: lần sau đọc lại cả bản. */
    public Extraction start(UUID companyId, UUID tenderId) {
        return start(companyId, tenderId, null);
    }

    /** Hai request tới cùng lúc đều qua được findRunning, nên ràng buộc trong database mới là chốt chặn cuối. */
    public Extraction start(UUID companyId, UUID tenderId, String content) {
        releaseStale(companyId, tenderId);
        try {
            var extraction = new Extraction(companyId, tenderId, Instant.now());
            extraction.readFrom(content);
            return extractionRepo.saveAndFlush(extraction);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "extraction_running",
                    "AI đang đọc HSMT của gói này. Tải lại trang để xem kết quả.");
        }
    }

    /** Lần trích đã chết vẫn giữ chỗ. Phải ghi ngay, vì Hibernate chạy insert trước update. */
    private void releaseStale(UUID companyId, UUID tenderId) {
        var stale = extractionRepo.findByCompanyIdAndTenderIdAndStatusAndUpdatedAtBefore(
                companyId, tenderId, ExtractionStatus.PENDING, Instant.now().minus(STALE_AFTER));
        for (var extraction : stale) {
            extraction.fail("Lần chạy bị gián đoạn.");
            extractionRepo.saveAndFlush(extraction);
        }
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
    public Extraction get(UUID companyId, UUID id) {
        return extractionRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy lần trích yêu cầu."));
    }

    public List<Extraction> list(UUID companyId, UUID tenderId) {
        return extractionRepo.findTop20ByCompanyIdAndTenderIdOrderByCreatedAtDesc(companyId, tenderId);
    }

    /**
     * Yêu cầu làm căn cứ được, của lần trích thành công mới nhất. Câu trượt cổng chưa sửa và xác nhận không
     * nằm ở đây, nên không vào soạn nháp, hỏi đáp, quét rủi ro hay chấm. Rỗng khi chưa trích lần nào.
     */
    public List<Requirement> latestRequirements(UUID companyId, UUID tenderId) {
        return latestExtracted(companyId, tenderId).stream().filter(Requirement::isUsable).toList();
    }

    /** Mọi yêu cầu của lần trích thành công mới nhất, kể cả câu trượt cổng. Chỉ để đếm, không làm căn cứ. */
    public List<Requirement> latestExtracted(UUID companyId, UUID tenderId) {
        return latestDone(companyId, tenderId)
                .map(e -> requirementRepo.findByExtractionIdInOrderByPageNumberAscNameAsc(List.of(e.getId())))
                .orElse(List.of());
    }

    /** Lấy một lần cho nhiều lần trích, gom theo ID của lần trích. */
    public Map<UUID, List<Requirement>> requirementsOf(Collection<UUID> extractionIds) {
        return requirementRepo.findByExtractionIdInOrderByPageNumberAscNameAsc(extractionIds).stream()
                .collect(Collectors.groupingBy(Requirement::getExtractionId));
    }

    /** Chỉ giữ yêu cầu có đủ số trang và câu trích. Có câu nào thiếu căn cứ thì cả lần trích là lỗi. */
    public void complete(UUID extractionId, ExtractionOutcome outcome, String changesJson) {
        var extraction = byId(extractionId);
        if (extraction.getStatus() != ExtractionStatus.PENDING) {
            return;
        }
        var items = outcome.items();
        if (!items.stream().allMatch(ExtractionLogic::hasSource)) {
            extraction.fail("AI trả kết quả thiếu số trang hoặc câu trích.");
            return;
        }
        var kept = carried(extractionId, outcome.kept());
        var known = kept.stream().map(r -> r.getName() + "\n" + r.getQuote()).collect(Collectors.toSet());
        var fresh = items.stream().filter(r -> !known.contains(r.name() + "\n" + r.quote()));
        requirementRepo.saveAll(Stream.concat(kept.stream(), fresh.map(r -> toRequirement(extractionId, r))).toList());
        extraction.amended(changesJson);
        extraction.done(outcome.mode());
    }

    /** Chép lúc lưu, để xác nhận người dùng vừa bấm trong lúc AI đọc cũng được giữ. */
    private List<Requirement> carried(UUID extractionId, Map<UUID, Integer> kept) {
        return requirementRepo.findByIdIn(kept.keySet()).stream()
                .map(r -> r.carryTo(extractionId, kept.get(r.getId())))
                .toList();
    }

    /** Lần trích xong gần nhất còn lưu HSMT đã đọc. Trống thì phải đọc cả HSMT. */
    public Optional<PreviousReading> previousReading(UUID companyId, UUID tenderId) {
        return latestDone(companyId, tenderId)
                .filter(e -> e.getSourceContent() != null)
                .map(e -> {
                    var old = requirementRepo.findByExtractionIdInOrderByPageNumberAscNameAsc(List.of(e.getId()));
                    return new PreviousReading(
                            DocumentLogic.splitPages(e.getSourceContent()),
                            old.stream().map(Requirement::getId).toList(),
                            old.stream().map(Requirement::getQuote).toList(),
                            e.getAiMode());
                });
    }

    /** Yêu cầu đã được trích xong lại sau thời điểm này. */
    public boolean readAgainAfter(UUID companyId, UUID tenderId, Instant moment) {
        return latestDone(companyId, tenderId).map(e -> e.getUpdatedAt().isAfter(moment)).orElse(false);
    }

    private Optional<Extraction> latestDone(UUID companyId, UUID tenderId) {
        return extractionRepo.findFirstByCompanyIdAndTenderIdAndStatusOrderByCreatedAtDesc(
                companyId, tenderId, ExtractionStatus.DONE);
    }

    private static Requirement toRequirement(UUID extractionId, RequirementData r) {
        var requirement =
                new Requirement(extractionId, r.name(), r.condition(), r.page(), r.quote(), r.severity());
        // Trượt cổng vẫn giữ nhóm: người dùng sửa rồi xác nhận thì yêu cầu này cần tới đúng agent.
        requirement.assign(r.group());
        if (r.guardPassed()) {
            requirement.measure(r.metric(), r.op(), r.value(), r.unit());
        } else {
            requirement.rejectByGuard(r.guardReason());
        }
        return requirement;
    }

    /** Lần đã xong thì giữ nguyên, để một job tới muộn không ghi đè. */
    public void fail(UUID extractionId, String reason) {
        var extraction = byId(extractionId);
        if (extraction.getStatus() == ExtractionStatus.PENDING) {
            extraction.fail(reason);
        }
    }

    static boolean hasSource(RequirementData r) {
        return r.page() > 0 && r.quote() != null && !r.quote().isBlank();
    }

    private Extraction byId(UUID id) {
        return extractionRepo.findById(id)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy lần trích yêu cầu."));
    }
}
