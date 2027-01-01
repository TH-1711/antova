package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.aihub.dto.AgentReply;
import vn.antova.aihub.dto.AgentRunStart;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.common.web.ApiException;

/** Việc cần bổ sung: agent dừng chờ người trả lời thì có một việc, xem và trả lời được từ ngoài phiên. */
class InfoRequestTest extends AgentSessionTestSupport {

    static final String REQUESTS = "/api/v1/info-requests";
    static final String OPEN = REQUESTS + "?status=OPEN";
    static final AgentRunView.Consult NO_DATA =
            new AgentRunView.Consult("finance", "CONTRACT", "Hợp đồng lớn nhất?", "NO_DATA", "", "");

    @Test
    void agentHoiThiCoDungMotViecDuDocPhienNhieuLan() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var session = openAsking(bid, token, asking("legal", 1, NO_DATA));

        read(session, token).andExpect(status().isOk());
        read(session, token).andExpect(status().isOk());

        read(OPEN, token).andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].agent").value("legal"))
                .andExpect(jsonPath("$.data[0].taskVersion").value(1))
                .andExpect(jsonPath("$.data[0].status").value("OPEN"))
                .andExpect(jsonPath("$.data[0].questions[0].capabilityKind").value("CONTRACT"))
                .andExpect(jsonPath("$.data[0].questions[0].page").value(12))
                .andExpect(jsonPath("$.data[0].askedAgents[0]").value("finance"))
                .andExpect(jsonPath("$.data[0].notifiedAt").isEmpty())
                .andExpect(jsonPath("$.data[0].answeredBy").isEmpty());
        read(bid + "/info-requests", token)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].agentSessionId").value(session.substring(session.lastIndexOf('/') + 1)));
    }

    @Test
    void traLoiQuaDanhSachViecThiAgentNhanDungBanVaViecDong() throws Exception {
        var token = register(newEmail());
        var session = openAsking(saveBid(token), token, asking("legal", 3));
        var sessionId = UUID.fromString(session.substring(session.lastIndexOf('/') + 1));
        when(aiClient.replyAgentRun(eq(sessionId), any(), eq("legal"), any(), eq(AgentRunView.class)))
                .thenReturn(view(sessionId, true, "NONE", running("legal", "COVER_LETTER")));
        var request = REQUESTS + "/" + firstId(token);

        answer(request, token).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("ANSWERED"))
                .andExpect(jsonPath("$.data.answeredBy").isNotEmpty())
                .andExpect(jsonPath("$.data.answeredAt").isNotEmpty());

        var sent = ArgumentCaptor.forClass(AgentReply.class);
        verify(aiClient).replyAgentRun(eq(sessionId), any(), eq("legal"), sent.capture(), eq(AgentRunView.class));
        assertThat(sent.getValue().action()).isEqualTo("ANSWER");
        assertThat(sent.getValue().version()).isEqualTo(3);
        assertThat(sent.getValue().text()).isEqualTo("Hợp đồng bảo trì năm 2025.");
        read(OPEN, token).andExpect(jsonPath("$.meta.total").value(0));
        read(REQUESTS + "?status=ANSWERED", token).andExpect(jsonPath("$.meta.total").value(1));
        // Trả lời lần hai không tới được agent.
        answer(request, token).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("agent_state_changed"));
        verify(aiClient, times(1)).replyAgentRun(any(), any(), anyString(), any(), any());
    }

    @Test
    void traLoiTrongPhienThiViecDongVaGhiNguoiTraLoi() throws Exception {
        var token = register(newEmail());
        var session = openAsking(saveBid(token), token, asking("legal", 1));
        var sessionId = UUID.fromString(session.substring(session.lastIndexOf('/') + 1));
        when(aiClient.replyAgentRun(eq(sessionId), any(), eq("legal"), any(), eq(AgentRunView.class)))
                .thenReturn(view(sessionId, true, "NONE", running("legal", "COVER_LETTER")));

        var body = "{\"agent\":\"legal\",\"action\":\"ANSWER\",\"version\":1,\"text\":\"Hợp đồng bảo trì.\"}";
        mvc.perform(json(session + "/replies", body).header("Authorization", token)).andExpect(status().isAccepted());

        read(REQUESTS + "?status=ANSWERED", token)
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].answeredBy").isNotEmpty());
    }

    @Test
    void agentSangBanMoiThiViecCuTuDongVaLanHoiMoiLaViecMoi() throws Exception {
        var token = register(newEmail());
        var session = openAsking(saveBid(token), token, asking("legal", 1));
        var sessionId = UUID.fromString(session.substring(session.lastIndexOf('/') + 1));
        when(aiClient.getAgentRun(eq(sessionId), any(), eq(AgentRunView.class)))
                .thenReturn(view(sessionId, false, "ANSWER", asking("legal", 2)));

        read(session, token).andExpect(status().isOk());

        read(REQUESTS, token).andExpect(jsonPath("$.meta.total").value(2));
        read(REQUESTS + "?status=ANSWERED", token)
                .andExpect(jsonPath("$.data[0].taskVersion").value(1))
                .andExpect(jsonPath("$.data[0].answeredBy").isEmpty());
        read(OPEN, token).andExpect(jsonPath("$.data[0].taskVersion").value(2));
    }

    @Test
    void agentLoiThiViecBiHuyVaHoiLaiDungCauCuThiMoLaiChuKhongThemDong() throws Exception {
        var token = register(newEmail());
        var session = openAsking(saveBid(token), token, asking("legal", 1));
        var sessionId = UUID.fromString(session.substring(session.lastIndexOf('/') + 1));
        var failed = new AgentRunView.Task(
                "legal", "COVER_LETTER", "FAILED", 1, null, null, null, null, "MODEL_ERROR", "Mô hình lỗi", "DECISION",
                List.of("RETRY"), null, null);
        when(aiClient.getAgentRun(eq(sessionId), any(), eq(AgentRunView.class)))
                .thenReturn(view(sessionId, false, "DECISION", failed))
                .thenReturn(view(sessionId, false, "ANSWER", asking("legal", 1)));

        read(session, token).andExpect(status().isOk());
        read(REQUESTS + "?status=CANCELLED", token).andExpect(jsonPath("$.meta.total").value(1));
        read(session, token).andExpect(status().isOk());

        read(REQUESTS, token).andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].status").value("OPEN"));
    }

    @Test
    void agentDaSangBanKhacThiTraLoiBiTuChoiVaViecConNguyen() throws Exception {
        var token = register(newEmail());
        openAsking(saveBid(token), token, asking("legal", 1));
        when(aiClient.replyAgentRun(any(), any(), eq("legal"), any(), eq(AgentRunView.class)))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "agent_state_changed", "Bản nháp đã đổi."));

        answer(REQUESTS + "/" + firstId(token), token).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("agent_state_changed"));

        read(OPEN, token).andExpect(jsonPath("$.meta.total").value(1));
    }

    @Test
    void congTyKhacKhongThayVaKhongTraLoiDuocViecNay() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        openAsking(bid, token, asking("legal", 1));
        var request = REQUESTS + "/" + firstId(token);
        var stranger = register(newEmail());

        read(OPEN, stranger).andExpect(jsonPath("$.meta.total").value(0));
        read(bid + "/info-requests", stranger).andExpect(status().isNotFound());
        answer(request, stranger).andExpect(status().isNotFound());
        verify(aiClient, times(0)).replyAgentRun(any(), any(), anyString(), any(), any());
    }

    @Test
    void dauVaoSaiThiBaoLoi() throws Exception {
        var token = register(newEmail());
        openAsking(saveBid(token), token, asking("legal", 1));

        read(REQUESTS + "?status=DANG_MO", token).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("unknown_status"));
        read(REQUESTS + "?perPage=500", token).andExpect(status().isBadRequest());
        var empty = json(REQUESTS + "/" + firstId(token) + "/answers", "{\"text\":\" \"}");
        mvc.perform(empty.header("Authorization", token)).andExpect(status().isBadRequest());
    }

    /** Mở một phiên mà ai-service trả các task đã cho, rồi trả địa chỉ của phiên. */
    private String openAsking(String bid, String token, AgentRunView.Task... tasks) throws Exception {
        confirmAll(extract(token, true), token);
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenAnswer(call -> {
            AgentRunStart start = call.getArgument(0);
            when(aiClient.getAgentRun(eq(start.runId()), any(), eq(AgentRunView.class)))
                    .thenReturn(view(start.runId(), false, "ANSWER", tasks));
            return view(start.runId(), false, "ANSWER", tasks);
        });
        return "/api/v1/agent-sessions/" + idOf(open(bid, token).andExpect(status().isAccepted()));
    }

    private String firstId(String token) throws Exception {
        var body = read(OPEN, token).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data[0].id");
    }

    private ResultActions answer(String request, String token) throws Exception {
        var body = "{\"text\":\"Hợp đồng bảo trì năm 2025.\"}";
        return mvc.perform(json(request + "/answers", body).header("Authorization", token));
    }
}
