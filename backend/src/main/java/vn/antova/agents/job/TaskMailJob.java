package vn.antova.agents.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.agents.dto.TaskDispatched;
import vn.antova.common.mail.TaskMailer;

/** Gửi mail sau khi task đã được lưu là đã gửi. Mail hỏng không làm hỏng việc giao task. */
@Component
public class TaskMailJob {

    private static final Logger LOG = LoggerFactory.getLogger(TaskMailJob.class);

    private final TaskMailer mailer;

    public TaskMailJob(TaskMailer mailer) {
        this.mailer = mailer;
    }

    @Async
    @TransactionalEventListener
    public void send(TaskDispatched event) {
        if (event.recipientEmail() == null) {
            LOG.warn("Task {} chưa có người đại diện phòng để gửi mail.", event.taskId());
            return;
        }
        try {
            mailer.taskAssigned(event.recipientEmail(), event.title());
        } catch (RuntimeException e) {
            LOG.warn("Không gửi được mail cho task {}", event.taskId(), e);
        }
    }
}
