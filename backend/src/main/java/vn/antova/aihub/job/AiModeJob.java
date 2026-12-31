package vn.antova.aihub.job;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.AiAccess;

/**
 * Hỏi FastAPI đang ở chế độ nào. Chưa biết thì hỏi lại sau 2 giây, biết rồi thì 30 giây một lần, để FastAPI
 * khởi động lại với chế độ khác cũng được cập nhật. Không hỏi được thì coi như chưa biết.
 */
@Component
public class AiModeJob {

    private static final Logger LOG = LoggerFactory.getLogger(AiModeJob.class);
    private static final long TICK_MILLIS = 2000;
    static final Duration RECHECK = Duration.ofSeconds(30);

    private final AiClient aiClient;
    private final AiAccess aiAccess;
    private final Clock clock;
    private volatile Instant nextAsk = Instant.MIN;

    public AiModeJob(AiClient aiClient, AiAccess aiAccess, Clock clock) {
        this.aiClient = aiClient;
        this.aiAccess = aiAccess;
        this.clock = clock;
    }

    @Async
    @Scheduled(initialDelayString = "${antova.ai.first-mode-check:0s}", fixedDelay = TICK_MILLIS)
    public void run() {
        if (clock.instant().isBefore(nextAsk)) {
            return;
        }
        // Dời hẹn trước khi hỏi, để nhịp sau không hỏi chồng lên lần đang chờ.
        nextAsk = clock.instant().plus(RECHECK);
        try {
            aiAccess.remember(aiClient.mode());
        } catch (RuntimeException e) {
            LOG.debug("Chưa hỏi được chế độ AI: {}", e.getMessage());
            aiAccess.forget();
            nextAsk = Instant.MIN;
        }
    }
}
