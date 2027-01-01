package vn.antova.aihub.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.dto.DraftRequested;
import vn.antova.aihub.service.DraftService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;

/** Nhờ AI soạn một mục hồ sơ, ngoài transaction. */
@Component
public class DraftJob {

    private static final Logger LOG = LoggerFactory.getLogger(DraftJob.class);

    private final AiClient aiClient;
    private final DraftService draftService;

    public DraftJob(AiClient aiClient, DraftService draftService) {
        this.aiClient = aiClient;
        this.draftService = draftService;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(DraftRequested event) {
        try {
            var result = aiClient.writeDraft(event.kind(), event.context(), event.lossCases());
            var citations = result.citations().stream().map(c -> new CitationData(c.page(), c.quote())).toList();
            draftService.complete(event.draftId(), result.mode(), result.content(), citations);
        } catch (AiException e) {
            LOG.warn("Soạn bản nháp {} thất bại: {}", event.draftId(), e.getMessage());
            draftService.fail(event.draftId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Soạn bản nháp {} thất bại", event.draftId(), e);
            draftService.fail(event.draftId(), null);
        }
    }
}
