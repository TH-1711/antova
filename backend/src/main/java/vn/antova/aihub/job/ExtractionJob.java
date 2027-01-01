package vn.antova.aihub.job;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.aihub.service.ExtractionService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;

/**
 * Gọi AI ngoài transaction: chạy sau khi service đã commit, chờ FastAPI mà không giữ kết nối database,
 * rồi mới gọi service (transaction mới) để lưu kết quả.
 */
@Component
public class ExtractionJob {

    private static final Logger LOG = LoggerFactory.getLogger(ExtractionJob.class);
    /** Câu trong needsReview không có điều kiện và mức độ, nên ghi như câu còn nghi ngờ. */
    private static final String REREAD = "Cần đọc lại trang gốc.";
    private static final String UNCLEAR = "Cần làm rõ";

    private final AiClient aiClient;
    private final ExtractionService extractionService;

    private final Duration retryDelay;

    public ExtractionJob(
            AiClient aiClient,
            ExtractionService extractionService,
            @Value("${antova.ai.retry-delay:2s}") Duration retryDelay) {
        this.aiClient = aiClient;
        this.extractionService = extractionService;
        this.retryDelay = retryDelay;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(ExtractionRequested event) {
        try {
            read(event);
        } catch (AiException e) {
            LOG.warn("Trích yêu cầu {} thất bại: {}", event.extractionId(), e.getMessage());
            extractionService.fail(event.extractionId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Trích yêu cầu {} thất bại", event.extractionId(), e);
            extractionService.fail(event.extractionId(), null);
        }
    }

    /** Lỗi tạm thời thì gọi lại, tới khi hết lượt. Lỗi khác ném ra ngay cho run ghi FAILED. */
    private void read(ExtractionRequested event) {
        var id = event.extractionId();
        var attempt = extractionService.begin(id);
        while (attempt.isPresent()) {
            var number = attempt.getAsInt();
            try {
                var result = aiClient.extractRequirements(event.tenderCode(), event.pages());
                if (extractionService.saving(id, number)) {
                    extractionService.complete(id, result.mode(), itemsOf(result));
                }
                return;
            } catch (AiException e) {
                if (!e.isRetryable() || number >= ExtractionService.MAX_ATTEMPTS) {
                    throw e;
                }
                LOG.warn("Trích yêu cầu {} lỗi tạm thời ở lần {}, chạy lại", id, number);
                pause();
                attempt = extractionService.retry(id, number);
            }
        }
    }

    /** Nghỉ giữa hai lần gọi, để dịch vụ vừa rớt kịp dậy. */
    private void pause() {
        try {
            Thread.sleep(retryDelay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị dừng trong lúc chờ chạy lại.", e);
        }
    }

    /** Câu trong needsReview cũng được lưu, để người dùng thấy và sửa thay vì mất hẳn. */
    private static List<RequirementData> itemsOf(ExtractResult result) {
        var checked = result.requirements().stream()
                .map(r -> new RequirementData(r.name(), r.condition(), r.page(), r.quote(), r.severity(),
                        r.metric(), r.op(), r.value(), r.unit(),
                        !Boolean.FALSE.equals(r.guardPassed()), r.guardReason()));
        var unproven = result.needsReview().stream()
                .map(u -> new RequirementData(u.name(), REREAD, u.page(), u.quote(), UNCLEAR,
                        null, null, null, null, false, u.reason()));
        return Stream.concat(checked, unproven).toList();
    }
}
