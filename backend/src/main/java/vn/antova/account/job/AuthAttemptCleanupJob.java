package vn.antova.account.job;

import java.util.concurrent.TimeUnit;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.antova.account.service.AuthAttemptService;

/** Xóa các lần thử đã hết hạn, để người dò nhiều email không làm bảng phình mãi. */
@Component
public class AuthAttemptCleanupJob {

    private final AuthAttemptService attemptService;

    public AuthAttemptCleanupJob(AuthAttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @Async
    @Scheduled(initialDelay = 1, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
    public void run() {
        attemptService.deleteExpired();
    }
}
