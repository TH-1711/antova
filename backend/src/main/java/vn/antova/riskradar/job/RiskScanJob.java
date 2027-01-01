package vn.antova.riskradar.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;
import vn.antova.riskradar.dto.RiskScanRequested;
import vn.antova.riskradar.dto.WarningData;
import vn.antova.riskradar.service.RiskScanService;

/** Nhờ AI so hồ sơ với các ca trượt cũ, ngoài transaction. */
@Component
public class RiskScanJob {

    private static final Logger LOG = LoggerFactory.getLogger(RiskScanJob.class);

    private final AiClient aiClient;
    private final RiskScanService riskScanService;

    public RiskScanJob(AiClient aiClient, RiskScanService riskScanService) {
        this.aiClient = aiClient;
        this.riskScanService = riskScanService;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(RiskScanRequested event) {
        try {
            var result = aiClient.scanRisks(event.context(), event.drafts(), event.lossCases());
            var items = result.warnings().stream()
                    .map(w -> new WarningData(
                            w.title(), w.detail(), w.severity(), w.lossCaseId(), w.page(), w.quote(),
                            w.explanationJson()))
                    .toList();
            riskScanService.complete(event.scanId(), result.mode(), items);
        } catch (AiException e) {
            LOG.warn("Quét rủi ro {} thất bại: {}", event.scanId(), e.getMessage());
            riskScanService.fail(event.scanId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Quét rủi ro {} thất bại", event.scanId(), e);
            riskScanService.fail(event.scanId(), null);
        }
    }
}
