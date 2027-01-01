package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.antova.aihub.dto.ScoreInput;
import vn.antova.aihub.dto.ScoreTurnRequested;
import vn.antova.common.ai.AiClient.ScoreTurnResult;
import vn.antova.common.ai.AiClient.TurnAsked;
import vn.antova.common.ai.AiClient.TurnProposal;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;

/** POST /api/v1/bids/{bidId}/score-turns: chạy nền, lưu lời đáp, không đụng kết quả chấm. */
class ScoreTurnTest extends ScoreTurnTestSupport {

    @Test
    void luotXongLuuLoiDapGoiYVaCauDangHoi() throws Exception {
        var token = register(newEmail());
        var requirement = confirmedRequirement(token);
        var bid = saveBid(token);
        aiReplies(new ScoreTurnResult(AiMode.MOCK, "Cao hơn mức yêu cầu.",
                new TurnProposal(REVENUE, new BigDecimal("6200000000"), "VND"),
                new TurnAsked(requirement, REVENUE)));

        var turn = send(bid, "{\"message\":\"  Khoảng 6,2 tỷ  \"}", token);

        assertThat(waitForStatus(turn, token)).isEqualTo("DONE");
        read(turn, token)
                .andExpect(jsonPath("$.data.message").value("Khoảng 6,2 tỷ"))
                .andExpect(jsonPath("$.data.aiMode").value("MOCK"))
                .andExpect(jsonPath("$.data.reply").value("Cao hơn mức yêu cầu."))
                .andExpect(jsonPath("$.data.proposal.value").value(6200000000L))
                .andExpect(jsonPath("$.data.asked.requirementId").value(requirement))
                .andExpect(jsonPath("$.data.asked.field").value(REVENUE));
        read(bid + "/score", token).andExpect(status().isNotFound());
    }

    @Test
    @SuppressWarnings("unchecked")
    void luotSauGuiKemYeuCauDaXacNhanVaLichSu() throws Exception {
        var token = register(newEmail());
        var requirement = confirmedRequirement(token);
        var bid = saveBid(token);
        aiReplies(plain("Doanh thu là bao nhiêu?"));
        waitForStatus(send(bid, "{}", token), token);
        clearInvocations(aiClient);

        waitForStatus(send(bid, "{\"message\":\"Khoảng 6 tỷ\"}", token), token);

        ArgumentCaptor<Object> score = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<List<ScoreTurnRequested.Detail>> details = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<ScoreTurnRequested.Exchange>> history = ArgumentCaptor.forClass(List.class);
        verify(aiClient).scoreTurn(score.capture(), details.capture(), history.capture(), anyString());
        assertThat(((ScoreInput) score.getValue()).requirements())
                .extracting(r -> r.id().toString()).containsExactly(requirement);
        assertThat(details.getValue()).extracting(d -> d.id().toString()).containsExactly(requirement);
        assertThat(history.getValue())
                .containsExactly(new ScoreTurnRequested.Exchange("", "Doanh thu là bao nhiêu?"));
    }

    @Test
    void goiYVaCauHoiSaiMauThiBoNhungGiuLoiDap() throws Exception {
        var token = register(newEmail());
        var requirement = confirmedRequirement(token);
        var bid = saveBid(token);
        var wrong = List.of(
                new ScoreTurnResult(AiMode.API, "a", new TurnProposal("finance.profit", BigDecimal.ONE, "VND"),
                        new TurnAsked("00000000-0000-4000-8000-00000000ffff", REVENUE)),
                new ScoreTurnResult(AiMode.API, "b", new TurnProposal(REVENUE, BigDecimal.ONE, "người"),
                        new TurnAsked(requirement, "finance.profit")),
                new ScoreTurnResult(AiMode.API, "c", new TurnProposal(REVENUE, new BigDecimal("6.2"), "VND"),
                        new TurnAsked(requirement, null)),
                new ScoreTurnResult(AiMode.API, "d", new TurnProposal(REVENUE, new BigDecimal("-1"), "VND"), null),
                new ScoreTurnResult(AiMode.API, "e", new TurnProposal(REVENUE, new BigDecimal("1e18"), "VND"), null));

        for (var result : wrong) {
            aiReplies(result);
            var turn = send(bid, "{\"message\":\"" + result.reply() + "\"}", token);

            assertThat(waitForStatus(turn, token)).isEqualTo("DONE");
            read(turn, token)
                    .andExpect(jsonPath("$.data.reply").value(result.reply()))
                    .andExpect(jsonPath("$.data.proposal").isEmpty())
                    .andExpect(jsonPath("$.data.asked").isEmpty());
        }
    }

    @Test
    void aiLoiHoacTraLoiKhongDungDuocThiLuotFailed() throws Exception {
        var token = register(newEmail());
        confirmedRequirement(token);
        var bid = saveBid(token);

        when(aiClient.scoreTurn(any(), anyList(), anyList(), anyString()))
                .thenThrow(new AiException("Chưa kết nối được dịch vụ AI.", null));
        var turn = send(bid, "{}", token);
        assertThat(waitForStatus(turn, token)).isEqualTo("FAILED");
        read(turn, token).andExpect(jsonPath("$.data.failureReason").value("Chưa kết nối được dịch vụ AI."));

        for (var reply : new String[] {null, " ", "x".repeat(4001)}) {
            aiReplies(plain(reply));
            assertThat(waitForStatus(send(bid, "{}", token), token)).isEqualTo("FAILED");
        }
    }

    @Test
    void chuaXacNhanYeuCauHoacTinQuaDaiThiKhongTaoLuot() throws Exception {
        var token = register(newEmail());
        extract(token);
        var bid = saveBid(token);

        mvc.perform(json(bid + "/score-turns", "{}").header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("no_confirmed_requirement"));
        mvc.perform(json(bid + "/score-turns", "{\"message\":\"" + "x".repeat(1001) + "\"}")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"));
        read(bid + "/score-turns", token).andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void congTyKhacKhongThayLuotCuaMinh() throws Exception {
        var token = register(newEmail());
        confirmedRequirement(token);
        var bid = saveBid(token);
        aiReplies(plain("Còn thiếu doanh thu."));
        var turn = send(bid, "{}", token);
        waitForStatus(turn, token);
        var stranger = register(newEmail());

        read(turn, stranger).andExpect(status().isNotFound());
        read(bid + "/score-turns", stranger).andExpect(status().isNotFound());
        mvc.perform(json(bid + "/score-turns", "{}").header("Authorization", stranger))
                .andExpect(status().isNotFound());
        mvc.perform(json(bid + "/score-turns", "{}")).andExpect(status().isUnauthorized());
    }

    @Test
    void guiHaiLanChiChayMotLuot() throws Exception {
        var token = register(newEmail());
        confirmedRequirement(token);
        var bid = saveBid(token);
        var release = new CountDownLatch(1);
        when(aiClient.scoreTurn(any(), anyList(), anyList(), anyString())).thenAnswer(call -> {
            release.await(WAIT_CEILING.toSeconds(), TimeUnit.SECONDS);
            return plain("Xong.");
        });

        var first = send(bid, "{\"message\":\"Vì sao chưa đạt?\"}", token);
        var again = send(bid, "{\"message\":\" Vì sao chưa đạt? \"}", token);
        mvc.perform(json(bid + "/score-turns", "{\"message\":\"Câu khác\"}").header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ai_running"));
        release.countDown();

        assertThat(again).isEqualTo(first);
        assertThat(waitForStatus(first, token)).isEqualTo("DONE");
        read(bid + "/score-turns", token).andExpect(jsonPath("$.data.length()").value(1));
    }
}
