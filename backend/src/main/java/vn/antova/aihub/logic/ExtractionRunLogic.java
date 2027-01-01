package vn.antova.aihub.logic;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.aihub.entity.ExtractionStep;
import vn.antova.aihub.repo.ExtractionRepo;

/** Lượt chạy nền của một lần trích: job nào được làm, đang ở bước nào, còn được gọi AI nữa không. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ExtractionRunLogic {

    /** Một lần đầu và hai lần chạy lại. */
    public static final int MAX_ATTEMPTS = 3;

    /** Dài hơn hẳn một lần chờ AI (60 giây), nên quá mức này nghĩa là job đang làm đã mất. */
    private static final Duration ABANDONED_AFTER = Duration.ofMinutes(3);

    private final ExtractionRepo extractionRepo;

    public ExtractionRunLogic(ExtractionRepo extractionRepo) {
        this.extractionRepo = extractionRepo;
    }

    /** Job nhận việc đang chờ. Trả số thứ tự lần gọi AI, trống khi việc không còn là của job này. */
    public OptionalInt begin(UUID id) {
        var waiting = extractionRepo.findById(id).filter(e -> e.getAttempts() < MAX_ATTEMPTS);
        return waiting.isPresent()
                ? advance(id, ExtractionStep.QUEUED, waiting.get().getAttempts(), ExtractionStep.READING, 1)
                : OptionalInt.empty();
    }

    /** Job giữ việc và tính thêm một lần gọi AI. */
    public OptionalInt retry(UUID id, int attempt) {
        return advance(id, ExtractionStep.READING, attempt, ExtractionStep.READING, 1);
    }

    /** false khi job khác đã lấy việc này, khi đó kết quả đang cầm phải bỏ. */
    public boolean saving(UUID id, int attempt) {
        return advance(id, ExtractionStep.READING, attempt, ExtractionStep.SAVING, 0).isPresent();
    }

    /** Việc bị bỏ dở mà người gọi vừa giành được để chạy lại. Đã hết lượt thì ghi lỗi và trả trống. */
    public Optional<Extraction> claimAbandoned(UUID companyId, UUID tenderId) {
        var before = Instant.now().minus(ABANDONED_AFTER);
        var abandoned = extractionRepo.findByCompanyIdAndTenderIdAndStatusAndUpdatedAtBefore(
                companyId, tenderId, ExtractionStatus.PENDING, before);
        if (abandoned.isEmpty()) {
            return Optional.empty();
        }
        var extraction = abandoned.getFirst();
        if (extraction.getAttempts() >= MAX_ATTEMPTS) {
            extraction.fail("Lần chạy bị gián đoạn.");
            return Optional.empty();
        }
        var claimed = extractionRepo.requeue(
                extraction.getId(), ExtractionStatus.PENDING, ExtractionStep.QUEUED, before, Instant.now());
        return claimed == 1 ? Optional.of(extraction) : Optional.empty();
    }

    private OptionalInt advance(UUID id, ExtractionStep from, int attempts, ExtractionStep to, int added) {
        var moved = extractionRepo.advance(
                id, ExtractionStatus.PENDING, from, attempts, to, added, Instant.now());
        return moved == 1 ? OptionalInt.of(attempts + added) : OptionalInt.empty();
    }
}
