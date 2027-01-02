package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.antova.aihub.dto.AgentEventsView;
import vn.antova.aihub.dto.AgentReplyRequest;
import vn.antova.aihub.dto.AgentRunStart;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.service.AgentSessionService;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.DossierLockService;

/** Phiên không dùng được nữa thì đóng được, và gói mở được phiên mới. */
class AgentSessionCancelTest extends AgentSessionTestSupport {

    private static final String SESSIONS = "/api/v1/agent-sessions/";

    @Autowired
    DossierLockService locks;

    @Autowired
    AgentSessionService sessions;

    @Autowired
    PlatformTransactionManager transactions;

    private AiMode aiMode = AiMode.MOCK;
    private String token;
    private String bid;

    @Test
    void dongPhienGiuPhanDaDuyetBoBanChoDuyetVaMoDuocPhienMoi() throws Exception {
        var first = openSession(waiting("finance", "CAPABILITY"));
        aiShows(first, false, "DECISION", approved("finance", "CAPABILITY"), waiting("technical", "TECHNICAL"));

        cancel(first).andExpect(status().isOk()).andExpect(jsonPath("$.data.open").value(false));

        read(bid + "/drafts", token).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].kind").value("CAPABILITY"));
        assertThat(idOf(open(bid, token).andExpect(status().isAccepted()))).isNotEqualTo(first.toString());
        // Đóng lần nữa không lỗi và không đụng tới phiên mới.
        cancel(first).andExpect(status().isOk());
        read(bid + "/agent-sessions", token)
                .andExpect(jsonPath("$.data[0].open").value(true))
                .andExpect(jsonPath("$.data[1].open").value(false));
    }

    @Test
    void agentDangSoanThiChuaDongDuoc() throws Exception {
        var id = openSession(running("finance", "CAPABILITY"));
        aiShows(id, true, "NONE", running("finance", "CAPABILITY"));

        cancel(id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("ai_running"));

        read(SESSIONS + id, token).andExpect(jsonPath("$.data.open").value(true));
    }

    @Test
    void aiMatLuotChayThiMoLaiLaPhienMoi() throws Exception {
        var lost = openSession(waiting("finance", "CAPABILITY"));
        aiLost(lost);

        var fresh = idOf(open(bid, token).andExpect(status().isAccepted()).andExpect(jsonPath("$.data.open").value(true)));

        assertThat(fresh).isNotEqualTo(lost.toString());
        verify(aiClient, times(2)).startAgentRun(any(), eq(AgentRunView.class));
        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(fresh))
                .andExpect(jsonPath("$.data[1].open").value(false));
    }

    @Test
    void chuaKetNoiDuocAiThiGiuPhienViChuaBietLuotChayConHayMat() throws Exception {
        var id = openSession(waiting("finance", "CAPABILITY"));
        when(aiClient.getAgentRun(eq(id), any(), eq(AgentRunView.class))).thenThrow(new AiException("Mất kết nối.", null));

        open(bid, token).andExpect(status().isBadGateway());
        cancel(id).andExpect(status().isBadGateway());

        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].open").value(true));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void dongPhienThiCauHoiDangChoCungBiBo(boolean lost) throws Exception {
        var id = openSession(asking("legal", 1));
        requests("OPEN", 1);
        if (lost) {
            aiLost(id);
        } else {
            aiShows(id, false, "ANSWER", asking("legal", 1));
        }

        cancel(id).andExpect(status().isOk());

        requests("OPEN", 0);
        requests("CANCELLED", 1);
    }

    @Test
    void docPhienChenVaoLucDongThiCauHoiDaBoKhongHienLai() throws Exception {
        var id = openSession(asking("legal", 1));
        var shown = view(id, false, "ANSWER", asking("legal", 1));
        var user = DossierLockTest.userOf(token);
        try (var pool = Executors.newSingleThreadExecutor()) {
            // Lệnh đóng giữ khóa của gói tới khi commit, nên lệnh đọc phải chờ rồi mới thấy phiên.
            new TransactionTemplate(transactions).<Future<?>>execute(held -> {
                sessions.cancel(user, id, shown);
                var reading = pool.submit(() -> sessions.snapshot(user, id, shown));
                assertThatThrownBy(() -> reading.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                return reading;
            }).get();
        }
        requests("OPEN", 0);
    }

    @Test
    void duyetDungLucNguoiKhacDongPhienThiPhanDaDuyetVanDuocLuu() throws Exception {
        var id = openSession(waiting("finance", "CAPABILITY"));
        var user = DossierLockTest.userOf(token);
        var seenByCancel = view(id, false, "DECISION", waiting("finance", "CAPABILITY"));
        sessions.reply(user, id, new AgentReplyRequest("finance", "APPROVE", 1, null, false));
        sessions.replied(user, id, "finance", view(id, true, "NONE", running("finance", "CAPABILITY")));
        sessions.cancel(user, id, seenByCancel);

        aiShows(id, false, "NONE", approved("finance", "CAPABILITY"));
        read(SESSIONS + id, token).andExpect(jsonPath("$.data.open").value(false));
        read(SESSIONS + id, token).andExpect(status().isOk());

        read(bid + "/drafts", token).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void dangMoThiChuaDongDuocViAiChuaLuuLuotChay() throws Exception {
        prepareBid();
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenThrow(new AiException("Chờ quá lâu.", null));
        open(bid, token).andExpect(status().isBadGateway());
        String id = JsonPath.read(
                read(bid + "/agent-sessions", token).andReturn().getResponse().getContentAsString(), "$.data[0].id");
        aiLost(UUID.fromString(id));

        cancel(UUID.fromString(id)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ai_running"));

        read(SESSIONS + id, token).andExpect(jsonPath("$.data.open").value(true));
    }

    @Test
    void phienDungAiThatMatLuotChayThiPhaiTuDong() throws Exception {
        aiMode = AiMode.API;
        var id = openSession(waiting("finance", "CAPABILITY"));
        aiLost(id);

        open(bid, token).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("agent_run_lost"));
        read(SESSIONS + id, token).andExpect(jsonPath("$.data.open").value(true));

        cancel(id).andExpect(status().isOk());
        assertThat(idOf(open(bid, token).andExpect(status().isAccepted()))).isNotEqualTo(id.toString());
    }

    @Test
    void phienMatLuotChayVanDocDuocVaPhienDaDongKhongMoiLamGi() throws Exception {
        var id = openSession(waiting("finance", "CAPABILITY"));
        aiShows(id, false, "DECISION", waiting("finance", "CAPABILITY"));
        cancel(id).andExpect(jsonPath("$.data.interaction").value("NONE"))
                .andExpect(jsonPath("$.data.lost").value(false))
                .andExpect(jsonPath("$.data.tasks[0].draft").value("Bản của finance"))
                .andExpect(jsonPath("$.data.tasks[0].interaction").value("NONE"))
                .andExpect(jsonPath("$.data.tasks[0].actions.length()").value(0));

        aiLost(id);
        when(aiClient.getAgentEvents(eq(id), any(), anyLong(), eq(AgentEventsView.class)))
                .thenThrow(ApiException.notFound("Không tìm thấy lượt soạn này."));
        read(SESSIONS + id, token).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lost").value(true))
                .andExpect(jsonPath("$.data.open").value(false))
                .andExpect(jsonPath("$.data.tasks.length()").value(0));
        read(SESSIONS + id + "/events?after=3", token).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.next").value(3));
    }

    @Test
    void nguoiKiaBiTuChoiVaBoPhienThiLuotDuocNhanVanCoPhien() throws Exception {
        prepareBid();
        var user = DossierLockTest.userOf(token);
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenAnswer(call -> {
            AgentRunStart start = call.getArgument(0);
            sessions.discard(user, start.runId());
            return view(start.runId(), false, "DECISION", waiting("finance", "CAPABILITY"));
        });

        var id = idOf(open(bid, token).andExpect(status().isAccepted()).andExpect(jsonPath("$.data.open").value(true)));

        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(id))
                .andExpect(jsonPath("$.data[0].aiMode").value("MOCK"));
    }

    @Test
    void congTyKhacVaHoSoDangKhoaThiKhongDongDuoc() throws Exception {
        var id = openSession(waiting("finance", "CAPABILITY"));
        aiShows(id, false, "DECISION", waiting("finance", "CAPABILITY"));

        cancel(id, register(newEmail())).andExpect(status().isNotFound());
        locks.lock(DossierLockTest.userOf(token), DossierLockTest.bidId(bid), "{}");
        cancel(id).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("dossier_locked"));

        read(SESSIONS + id, token).andExpect(jsonPath("$.data.open").value(true));
    }

    private UUID openSession(AgentRunView.Task task) throws Exception {
        prepareBid();
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenAnswer(call -> {
            AgentRunStart start = call.getArgument(0);
            var run = view(start.runId(), "RUNNING".equals(task.status()), task.interaction(), task);
            return new AgentRunView(run.id(), run.bidId(), aiMode, run.busy(), run.interaction(), run.tasks(),
                    run.plan(), run.summary());
        });
        return UUID.fromString(idOf(open(bid, token)));
    }

    private void prepareBid() throws Exception {
        token = register(newEmail());
        bid = saveBid(token);
        confirmAll(extract(token, true), token);
    }

    private void requests(String status, int total) throws Exception {
        read("/api/v1/info-requests?status=" + status, token).andExpect(jsonPath("$.meta.total").value(total));
    }

    private void aiShows(UUID id, boolean busy, String interaction, AgentRunView.Task... tasks) {
        when(aiClient.getAgentRun(eq(id), any(), eq(AgentRunView.class))).thenReturn(view(id, busy, interaction, tasks));
    }

    /** ai-service khởi động lại mà không có database. */
    private void aiLost(UUID id) {
        when(aiClient.getAgentRun(eq(id), any(), eq(AgentRunView.class)))
                .thenThrow(ApiException.notFound("Không tìm thấy lượt soạn này."));
    }

    private ResultActions cancel(UUID id) throws Exception {
        return cancel(id, token);
    }

    private ResultActions cancel(UUID id, String as) throws Exception {
        return mvc.perform(post(SESSIONS + id + "/cancellations").header("Authorization", as));
    }
}
