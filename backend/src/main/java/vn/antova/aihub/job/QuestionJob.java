package vn.antova.aihub.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.CasesUsed;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.dto.QuestionAsked;
import vn.antova.aihub.service.QuestionService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;

/** Nhờ AI trả lời một câu hỏi của TovaBot, ngoài transaction. */
@Component
public class QuestionJob {

    private static final Logger LOG = LoggerFactory.getLogger(QuestionJob.class);

    private final AiClient aiClient;
    private final QuestionService questionService;

    public QuestionJob(AiClient aiClient, QuestionService questionService) {
        this.aiClient = aiClient;
        this.questionService = questionService;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(QuestionAsked event) {
        try {
            var result = aiClient.answer(
                    event.companyId(), event.context().tender().id(), event.text(), event.context(), event.pages(),
                    event.lossCases());
            var citations = result.citations().stream().map(c -> new CitationData(c.page(), c.quote())).toList();
            var cases = new CasesUsed(result.caseIds(), event.caseIds());
            questionService.complete(event.questionId(), result.mode(), result.found(), result.answer(), citations,
                    cases, result.explanationJson());
        } catch (AiException e) {
            LOG.warn("Trả lời câu hỏi {} thất bại: {}", event.questionId(), e.getMessage());
            questionService.fail(event.questionId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Trả lời câu hỏi {} thất bại", event.questionId(), e);
            questionService.fail(event.questionId(), null);
        }
    }
}
