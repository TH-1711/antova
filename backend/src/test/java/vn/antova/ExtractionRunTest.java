package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;

/** M2-30: chạy nền có giới hạn, tự chạy lại, bước và phần trăm. */
class ExtractionRunTest extends DossierTestSupport {

    private static final ExtractResult RESULT = new ExtractResult(AiMode.MOCK, List.of(
            new ExtractedRequirement("Hợp đồng tương tự", ">= 900.000.000 VND", 1, "Có quy mô", "Gây loại")));

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void loiMangThiChayLaiDungHaiLanRoiBaoLoi() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenThrow(networkError());
        var token = register(newEmail());

        var location = extractOnce(token);

        assertThat(waitForStatus(location, token)).isEqualTo("FAILED");
        verify(aiClient, times(3)).extractRequirements(anyString(), anyList());
    }

    @Test
    void chayLaiThanhCongThiXong() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList()))
                .thenThrow(networkError(), networkError())
                .thenReturn(RESULT);
        var token = register(newEmail());

        var location = extractOnce(token);

        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        read(location, token)
                .andExpect(jsonPath("$.data.step").value("DONE"))
                .andExpect(jsonPath("$.data.percent").value(100));
        verify(aiClient, times(3)).extractRequirements(anyString(), anyList());
    }

    @Test
    void loiNoiDungThiKhongChayLai() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList()))
                .thenThrow(new AiException("AI chưa trả được kết quả đúng mẫu.", new IllegalStateException()));
        var token = register(newEmail());

        var location = extractOnce(token);

        assertThat(waitForStatus(location, token)).isEqualTo("FAILED");
        read(location, token)
                .andExpect(jsonPath("$.data.step").value("FAILED"))
                .andExpect(jsonPath("$.data.failureReason").value("AI chưa trả được kết quả đúng mẫu."));
        verify(aiClient, times(1)).extractRequirements(anyString(), anyList());
    }

    @Test
    void muoiViecThiKhongQuaBonViecGoiAiCungLuc() throws Exception {
        var running = new AtomicInteger();
        var most = new AtomicInteger();
        var release = new CountDownLatch(1);
        when(aiClient.extractRequirements(anyString(), anyList())).thenAnswer(call -> {
            most.accumulateAndGet(running.incrementAndGet(), Math::max);
            release.await(20, TimeUnit.SECONDS);
            running.decrementAndGet();
            return RESULT;
        });
        var tokens = new ArrayList<String>();
        var locations = new ArrayList<String>();
        for (int i = 0; i < 10; i++) {
            tokens.add(register(newEmail()));
            locations.add(extractOnce(tokens.get(i)));
        }

        Thread.sleep(500);
        assertThat(running.get()).isEqualTo(4);
        read(locations.get(9), tokens.get(9))
                .andExpect(jsonPath("$.data.step").value("QUEUED"))
                .andExpect(jsonPath("$.data.percent").value(0));
        read(locations.get(0), tokens.get(0))
                .andExpect(jsonPath("$.data.step").value("READING"))
                .andExpect(jsonPath("$.data.percent").value(20));
        release.countDown();

        for (int i = 0; i < 10; i++) {
            assertThat(waitForStatus(locations.get(i), tokens.get(i))).isEqualTo("DONE");
        }
        assertThat(most.get()).isEqualTo(4);
    }

    @Test
    void trangThaiHoSoChiCongTyMinhXemDuoc() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(RESULT);
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var bid = saveBid(owner);

        read(bid + "/status", owner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NONE"))
                .andExpect(jsonPath("$.data.percent").value(0));
        waitForStatus(extractOnce(owner), owner);

        read(bid + "/status", owner)
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.step").value("DONE"))
                .andExpect(jsonPath("$.data.percent").value(100));
        read(bid + "/status", stranger).andExpect(status().isNotFound());
    }

    @Test
    void viecBiBoDoDuocChayLaiKhiCoNguoiHoiTrangThai() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(RESULT);
        var token = register(newEmail());
        var bid = saveBid(token);
        var location = extractOnce(token);
        waitForStatus(location, token);
        abandon(location, 1, Duration.ofMinutes(4));

        read(bid + "/status", token).andExpect(status().isOk());

        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        verify(aiClient, times(2)).extractRequirements(anyString(), anyList());
    }

    @Test
    void viecBiBoDoDaHetLuotThiBaoLoiChuKhongGoiThem() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(RESULT);
        var token = register(newEmail());
        var location = extractOnce(token);
        waitForStatus(location, token);
        abandon(location, 3, Duration.ofMinutes(4));

        mvc.perform(get(TENDER + "/extractions").header("Authorization", token))
                .andExpect(jsonPath("$.data[0].status").value("FAILED"));
        verify(aiClient, times(1)).extractRequirements(anyString(), anyList());
    }

    @Test
    void viecConMoiThiKhongBiChayLai() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(RESULT);
        var token = register(newEmail());
        var location = extractOnce(token);
        waitForStatus(location, token);
        abandon(location, 1, Duration.ofMinutes(2));

        read(location, token).andExpect(jsonPath("$.data.status").value("PENDING"));
        Thread.sleep(200);

        read(location, token).andExpect(jsonPath("$.data.status").value("PENDING"));
        verify(aiClient, times(1)).extractRequirements(anyString(), anyList());
    }

    private String extractOnce(String token) throws Exception {
        return mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
    }

    /** Dựng lại cảnh backend tắt giữa chừng: lần trích còn PENDING mà lâu rồi không đổi. */
    private void abandon(String location, int attempts, Duration age) {
        var id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        jdbc.update("update extraction set status = 'PENDING', step = 'READING', running = true, "
                + "attempts = ?, updated_at = ? where id = ?", attempts, Timestamp.from(Instant.now().minus(age)), id);
    }

    private static AiException networkError() {
        return new AiException("Chưa kết nối được dịch vụ AI.", new IllegalStateException(), true);
    }
}
