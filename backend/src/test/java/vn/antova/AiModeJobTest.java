package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.antova.aihub.job.AiModeJob;
import vn.antova.common.ai.AiClient;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.AiAccess;

/** Backend theo kịp chế độ của FastAPI: lên chậm hơn, tắt giữa chừng, khởi động lại với chế độ khác. */
class AiModeJobTest {

    private static final UUID APPROVED = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    private final AiClient aiClient = mock(AiClient.class);
    private final Clock clock = mock(Clock.class);
    private final AiAccess access = new AiAccess(Set.of(APPROVED));
    private final AiModeJob job = new AiModeJob(aiClient, access, clock);
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void dongHoGia() {
        when(clock.instant()).thenAnswer(call -> now);
    }

    @Test
    void fastApiLenChamThiNhipSauHoiLaiNgay() {
        when(aiClient.mode()).thenThrow(new IllegalStateException("chưa lên")).thenReturn(AiMode.MOCK);
        assertBlocked("Chưa kết nối được dịch vụ AI");
        job.run();
        assertBlocked("Chưa kết nối được dịch vụ AI");
        assertThat(access.check(APPROVED)).isTrue();
        job.run();
        assertThat(access.check(OTHER)).isFalse();
    }

    @Test
    void daBietThiKhongHoiLienTuc() {
        when(aiClient.mode()).thenReturn(AiMode.MOCK);
        job.run();
        now = now.plusSeconds(2);
        job.run();
        verify(aiClient, times(1)).mode();
    }

    @Test
    void fastApiDoiCheDoThiCapNhatTheo() {
        when(aiClient.mode()).thenReturn(AiMode.MOCK, AiMode.API, AiMode.MOCK);
        job.run();
        assertThat(access.check(OTHER)).isFalse();
        runAfter(Duration.ofSeconds(30));
        assertBlocked("chưa được bật cho công ty");
        assertThat(access.check(APPROVED)).isTrue();
        runAfter(Duration.ofSeconds(30));
        assertThat(access.check(OTHER)).isFalse();
    }

    @Test
    void fastApiTatThiQuenCheDoCu() {
        when(aiClient.mode()).thenReturn(AiMode.MOCK).thenThrow(new IllegalStateException("đã tắt"));
        job.run();
        runAfter(Duration.ofSeconds(30));
        assertBlocked("Chưa kết nối được dịch vụ AI");
    }

    private void runAfter(Duration wait) {
        now = now.plus(wait);
        job.run();
    }

    private void assertBlocked(String message) {
        assertThatThrownBy(() -> access.check(OTHER)).hasMessageContaining(message);
    }
}
