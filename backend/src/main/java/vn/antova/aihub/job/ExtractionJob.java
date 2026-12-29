package vn.antova.aihub.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.aihub.service.ExtractionService;
import vn.antova.common.ai.AiClient;

/**
 * Gọi AI ngoài transaction: chạy sau khi service đã commit, chờ FastAPI mà không giữ kết nối database,
 * rồi mới gọi service (transaction mới) để lưu kết quả.
 */
@Component
public class ExtractionJob {

    private static final Logger LOG = LoggerFactory.getLogger(ExtractionJob.class);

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
            var items = aiClient.extractRequirements(event.tenderCode()).stream()
                    .map(r -> new RequirementData(r.name(), r.condition(), r.page(), r.quote(), r.severity()))
                    .toList();
            extractionService.complete(event.extractionId(), items);
        } catch (RuntimeException e) {
            LOG.warn("Trích yêu cầu {} thất bại", event.extractionId(), e);
            extractionService.fail(event.extractionId());
        }
    }
}
