package vn.antova.aihub.job;

import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.aihub.service.ExtractionService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiException;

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

    public ExtractionJob(AiClient aiClient, ExtractionService extractionService) {
        this.aiClient = aiClient;
        this.extractionService = extractionService;
    }

    @Async
    @TransactionalEventListener
    public void run(ExtractionRequested event) {
        try {
            var result = aiClient.extractRequirements(event.tenderCode(), event.pages());
            extractionService.complete(event.extractionId(), result.mode(), itemsOf(result));
        } catch (AiException e) {
            LOG.warn("Trích yêu cầu {} thất bại: {}", event.extractionId(), e.getMessage());
            extractionService.fail(event.extractionId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Trích yêu cầu {} thất bại", event.extractionId(), e);
            extractionService.fail(event.extractionId(), null);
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
