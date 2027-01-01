package vn.antova.aihub.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.ScoreTurnAsked;
import vn.antova.aihub.dto.ScoreTurnProposal;
import vn.antova.aihub.dto.ScoreTurnRequested;
import vn.antova.aihub.service.ScoreTurnService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;

/** Nhờ AI đáp một lượt chấm, ngoài transaction. */
@Component
public class ScoreTurnJob {

    private static final Logger LOG = LoggerFactory.getLogger(ScoreTurnJob.class);

    private final AiClient aiClient;
    private final ScoreTurnService turnService;

    public ScoreTurnJob(AiClient aiClient, ScoreTurnService turnService) {
        this.aiClient = aiClient;
        this.turnService = turnService;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(ScoreTurnRequested event) {
        try {
            var result = aiClient.scoreTurn(event.score(), event.details(), event.history(), event.message());
            var proposal = result.proposal() == null
                    ? null
                    : new ScoreTurnProposal(
                            result.proposal().field(), result.proposal().value(), result.proposal().unit());
            var asked = result.asked() == null
                    ? null
                    : new ScoreTurnAsked(result.asked().requirementId(), result.asked().field());
            var sent = event.details().stream().map(ScoreTurnRequested.Detail::id).toList();
            turnService.complete(event.turnId(), result.mode(), result.reply(), proposal, asked, sent);
        } catch (AiException e) {
            LOG.warn("Lượt chấm {} thất bại: {}", event.turnId(), e.getMessage());
            turnService.fail(event.turnId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Lượt chấm {} thất bại", event.turnId(), e);
            turnService.fail(event.turnId(), null);
        }
    }
}
