package vn.antova.forecast.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;
import vn.antova.forecast.dto.ReasonReadingRequested;
import vn.antova.forecast.dto.SignalData;
import vn.antova.forecast.service.PreferenceService;

/** Nhờ AI đọc câu lý do NO GO, ngoài transaction. Lỗi ở đây không ảnh hưởng tới NO GO đã lưu. */
@Component
public class ReasonReadingJob {

    private static final Logger LOG = LoggerFactory.getLogger(ReasonReadingJob.class);

    private final AiClient aiClient;
    private final PreferenceService preferenceService;

    public ReasonReadingJob(AiClient aiClient, PreferenceService preferenceService) {
        this.aiClient = aiClient;
        this.preferenceService = preferenceService;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(ReasonReadingRequested event) {
        try {
            var result = aiClient.readReason(event.reason(), event.tender());
            var signals = result.signals().stream().map(s -> new SignalData(s.topic(), s.quote())).toList();
            preferenceService.complete(event.readingId(), result.mode(), signals);
        } catch (AiException e) {
            LOG.warn("Đọc lý do {} thất bại: {}", event.readingId(), e.getMessage());
            preferenceService.fail(event.readingId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Đọc lý do {} thất bại", event.readingId(), e);
            preferenceService.fail(event.readingId(), null);
        }
    }
}
