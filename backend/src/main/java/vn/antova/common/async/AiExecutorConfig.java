package vn.antova.common.async;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Bộ chạy nền của các job gọi AI: nhiều nhất MAX_RUNNING việc cùng lúc, việc tới sau xếp hàng.
 * TODO(M2-30): hàng đợi nằm trong bộ nhớ của từng instance, tắt backend là mất. Làm thật thì dùng hàng đợi bền.
 */
@Configuration
public class AiExecutorConfig {

    public static final String NAME = "aiExecutor";
    public static final int MAX_RUNNING = 4;

    /** defaultCandidate = false để Spring vẫn tạo bộ chạy mặc định cho phần còn lại của app. */
    @Bean(name = NAME, defaultCandidate = false)
    ThreadPoolTaskExecutor aiExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(MAX_RUNNING);
        executor.setThreadNamePrefix("ai-");
        return executor;
    }
}
