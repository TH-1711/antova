package vn.antova.agents.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.agents.dto.TaskQueued;
import vn.antova.agents.dto.WorkPackage;
import vn.antova.agents.service.TaskRunService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.async.AiExecutorConfig;

/** Nhờ agent của phòng chuẩn bị gói việc, ngoài transaction. */
@Component
public class TaskRunJob {

    private static final Logger LOG = LoggerFactory.getLogger(TaskRunJob.class);

    private final AiClient aiClient;
    private final TaskRunService runService;

    public TaskRunJob(AiClient aiClient, TaskRunService runService) {
        this.aiClient = aiClient;
        this.runService = runService;
    }

    @Async(AiExecutorConfig.NAME)
    @TransactionalEventListener
    public void run(TaskQueued event) {
        var user = event.user();
        try {
            var input = runService.start(user, event.taskId());
            if (input.isEmpty()) {
                return;
            }
            var result = aiClient.workPackage(input.get());
            var pack = new WorkPackage(
                    result.checklist().stream()
                            .map(i -> new WorkPackage.Item(i.text(), i.done(), i.page())).toList(),
                    result.citations().stream().map(c -> new WorkPackage.Cite(c.page(), c.quote())).toList(),
                    result.missing().stream()
                            .map(q -> new WorkPackage.Question(q.question(), q.page())).toList(),
                    result.proposals().stream()
                            .map(p -> new WorkPackage.Proposal(p.departmentCode(), p.title(), p.detail())).toList(),
                    result.notes());
            runService.complete(user, event.taskId(), result.content(), result.mode().name(), pack);
        } catch (AiException e) {
            LOG.warn("Agent chạy task {} thất bại: {}", event.taskId(), e.getMessage());
            runService.fail(user, event.taskId(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Agent chạy task {} thất bại", event.taskId(), e);
            runService.fail(user, event.taskId(), null);
        }
    }
}
