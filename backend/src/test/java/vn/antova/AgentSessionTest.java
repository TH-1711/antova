package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.aihub.dto.AgentEventsView;
import vn.antova.aihub.dto.AgentReply;
import vn.antova.aihub.dto.AgentRunStart;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.dto.CitationData;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.DossierLockService;

/** Phiên làm việc với đội agent soạn hồ sơ: mở, đọc, trả lời, lưu phần đã duyệt. ai-service là bản giả. */
class AgentSessionTest extends DossierTestSupport {

    static final String GROUP = "tai_chinh";
    static final String DRAFT_KIND = "{\"kind\":\"DRAFT\"}";
    static final List<String> DECIDE = List.of("APPROVE", "RETURN");

    private final List<AgentRunStart> started = new ArrayList<>();

    @Autowired
    DossierLockService locks;

    @Test
    void nhomCuaYeuCauDuocLuuKhiTrichVaTrongKhiAiKhongGan() throws Exception {
        var token = register(newEmail());
        var location = extract(token, true);

        read(location, token)
                .andExpect(jsonPath("$.data.requirements[0].group").value(GROUP))
                .andExpect(jsonPath("$.data.requirements[1].group").isEmpty());
    }

    @Test
    void moPhienChiGuiYeuCauDaXacNhanCoNhomVaTraAnhChup() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"));

        var opened = open(bid, token).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.kind").value("DRAFT"))
                .andExpect(jsonPath("$.data.aiMode").value("MOCK"))
                .andExpect(jsonPath("$.data.open").value(true))
                .andExpect(jsonPath("$.data.interaction").value("DECISION"))
                .andExpect(jsonPath("$.data.skippedRequirements").value(1))
                .andExpect(jsonPath("$.data.scoreWarning").isEmpty())
                .andExpect(jsonPath("$.data.tasks[0].agent").value("finance"))
                .andExpect(jsonPath("$.data.tasks[0].actions[0]").value("APPROVE"))
                .andExpect(jsonPath("$.data.tasks[0].consults[0].to").value("finance"))
                .andExpect(jsonPath("$.data.tasks[0].consults[0].status").value("ANSWERED"))
                .andExpect(jsonPath("$.data.tasks[0].consults[0].reason").value("Tài chính có dữ liệu"))
                .andExpect(jsonPath("$.data.plan.assigned[0].brief").value("Viết theo hướng cần bổ sung"))
                .andExpect(jsonPath("$.data.plan.skipped[0].agent").value("people"))
                .andExpect(jsonPath("$.data.plan.fallback").value(false))
                .andExpect(jsonPath("$.data.summary.nextSteps[0]").value("Xem bản nháp rồi duyệt"))
                .andReturn().getResponse();

        var sent = started.getFirst();
        String id = JsonPath.read(opened.getContentAsString(), "$.data.id");
        assertThat(opened.getHeader("Location")).isEqualTo("/api/v1/agent-sessions/" + id);
        // Mã phiên cũng là mã lượt chạy bên ai-service, và chỉ yêu cầu có nhóm mới được giao.
        assertThat(sent.runId()).hasToString(id);
        assertThat(sent.requirements()).extracting(AgentRunStart.Requirement::group).containsExactly(GROUP);
        assertThat(sent.agents()).containsExactly("finance", "technical", "people", "legal");
        assertThat(sent.closingAt()).isNotNull();
        assertThat(sent.tender().id()).isEqualTo(TENDER_ID);
        // Đầu vào chấm đi kèm, và yêu cầu mang đúng mã của nó trong đầu vào chấm.
        assertThat(sent.score().dossierId()).isEqualTo(TENDER_ID);
        assertThat(sent.score().requirements()).extracting(t -> t.id())
                .contains(sent.requirements().getFirst().id());
        assertThat(sent.score().requirements()).anySatisfy(t -> assertThat(t.metric()).isEqualTo("avg_revenue"));
    }

    @Test
    void bamHaiLanChiCoMotLuotChay() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"));
        var first = idOf(open(bid, token));
        when(aiClient.getAgentRun(eq(UUID.fromString(first)), any(), eq(AgentRunView.class)))
                .thenReturn(view(UUID.fromString(first), false, "DECISION", waiting("finance", "CAPABILITY")));

        assertThat(idOf(open(bid, token))).isEqualTo(first);

        verify(aiClient, times(1)).startAgentRun(any(), eq(AgentRunView.class));
        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void khongCoYeuCauDaXacNhanCoNhomThiKhongMoPhien() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, false), token);

        open(bid, token).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("no_grouped_requirement"));

        verify(aiClient, never()).startAgentRun(any(), any());
        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void congTyKhacKhongThayVaKhongTraLoiDuoc() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"));
        var session = "/api/v1/agent-sessions/" + idOf(open(bid, token));
        var stranger = register(newEmail());

        read(session, stranger).andExpect(status().isNotFound());
        reply(session, stranger, "APPROVE").andExpect(status().isNotFound());
        read(bid + "/agent-sessions", stranger).andExpect(status().isNotFound());
        mvc.perform(get(session)).andExpect(status().isUnauthorized());
        verify(aiClient, never()).replyAgentRun(any(), any(), anyString(), any(), any());
    }

    @Test
    void traLoiGuiDungAgentVaGioDongThauHienTai() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"));
        var id = UUID.fromString(idOf(open(bid, token)));
        when(aiClient.replyAgentRun(eq(id), any(), eq("finance"), any(), eq(AgentRunView.class)))
                .thenReturn(view(id, true, "NONE", running("finance", "CAPABILITY")));

        reply("/api/v1/agent-sessions/" + id, token, "APPROVE").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.busy").value(true))
                .andExpect(jsonPath("$.data.tasks[0].step").value("WRITE"));

        var sent = ArgumentCaptor.forClass(AgentReply.class);
        verify(aiClient).replyAgentRun(eq(id), any(), eq("finance"), sent.capture(), eq(AgentRunView.class));
        assertThat(sent.getValue().action()).isEqualTo("APPROVE");
        assertThat(sent.getValue().version()).isEqualTo(1);
        assertThat(sent.getValue().closingAt()).isEqualTo(started.getFirst().closingAt());
        assertThat(sent.getValue().score().dossierId()).isEqualTo(TENDER_ID);
    }

    @Test
    void phanDaDuyetVaoBangDraftMotLanRoiPhienDong() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"), waiting("people", "PERSONNEL"));
        var id = UUID.fromString(idOf(open(bid, token)));
        var session = "/api/v1/agent-sessions/" + id;
        when(aiClient.getAgentRun(eq(id), any(), eq(AgentRunView.class)))
                .thenReturn(view(id, false, "NONE", approved("finance", "CAPABILITY"), approved("people", "PERSONNEL")));

        // Đọc hai lần: lần sau không lưu thêm bản nào.
        read(session, token).andExpect(jsonPath("$.data.open").value(false));
        read(session, token).andExpect(jsonPath("$.data.tasks[0].status").value("DONE"));

        read(bid + "/drafts", token)
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[?(@.kind == 'CAPABILITY')].content").value("Bản của finance"))
                .andExpect(jsonPath("$.data[?(@.kind == 'PERSONNEL')].review").value("APPROVED"))
                .andExpect(jsonPath("$.data[?(@.kind == 'CAPABILITY')].citations[0].page").value(20));
        // Phiên đã đóng nên gói mở được phiên mới.
        assertThat(idOf(open(bid, token))).isNotEqualTo(id.toString());
    }

    @Test
    void dangKhoaHoSoThiKhongMoKhongTraLoiVaLuuBuSauKhiMoKhoa() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"));
        var id = UUID.fromString(idOf(open(bid, token)));
        var session = "/api/v1/agent-sessions/" + id;
        when(aiClient.getAgentRun(eq(id), any(), eq(AgentRunView.class)))
                .thenReturn(view(id, false, "NONE", approved("finance", "CAPABILITY")));
        var user = DossierLockTest.userOf(token);
        var lockId = locks.lock(user, DossierLockTest.bidId(bid), "{}").id();

        open(bid, token).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("dossier_locked"));
        reply(session, token, "APPROVE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("dossier_locked"));
        verify(aiClient, never()).replyAgentRun(any(), any(), anyString(), any(), any());
        read(session, token).andExpect(status().isOk()).andExpect(jsonPath("$.data.open").value(true));
        read(bid + "/drafts", token).andExpect(jsonPath("$.data.length()").value(0));

        locks.unlock(user, DossierLockTest.bidId(bid), lockId, "Sửa hồ sơ");
        read(session, token).andExpect(jsonPath("$.data.open").value(false));
        read(bid + "/drafts", token).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void aiTuChoiThiBoPhienConMatKetNoiThiGiuMaDeMoLai() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        var refused = new ApiException(HttpStatus.valueOf(422), "input_rejected", "Có giá dự thầu ở ghi chú.");
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenThrow(refused);

        open(bid, token).andExpect(status().is(422)).andExpect(jsonPath("$.error.code").value("input_rejected"));
        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data.length()").value(0));

        var sent = ArgumentCaptor.forClass(AgentRunStart.class);
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenThrow(new AiException("Mất kết nối.", null));
        open(bid, token).andExpect(status().isBadGateway());
        read(bid + "/agent-sessions", token)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].aiMode").isEmpty());
        aiStarts(waiting("finance", "CAPABILITY"));
        open(bid, token).andExpect(status().isAccepted()).andExpect(jsonPath("$.data.aiMode").value("MOCK"));

        verify(aiClient, times(3)).startAgentRun(sent.capture(), eq(AgentRunView.class));
        // Lần mở lại gửi đúng mã của lần mất kết nối, nên ai-service không tạo lượt thứ hai.
        assertThat(sent.getAllValues().get(2).runId()).isEqualTo(sent.getAllValues().get(1).runId());
        assertThat(sent.getAllValues().get(1).runId()).isNotEqualTo(sent.getAllValues().get(0).runId());
    }

    @Test
    void yeuCauGayLoaiKhongDatChiCanhBaoKhongChanMoPhien() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var ids = confirmAll(extract(token, true), token);
        score(token, ids.getFirst(), "khong_dat");
        aiStarts(waiting("finance", "CAPABILITY"));

        open(bid, token).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.scoreWarning.scoredAt").isNotEmpty())
                .andExpect(jsonPath("$.data.scoreWarning.rejected.length()").value(1))
                .andExpect(jsonPath("$.data.scoreWarning.rejected[0].requirementId").value(ids.getFirst()))
                .andExpect(jsonPath("$.data.scoreWarning.rejected[0].page").value(1));

        score(token, ids.getFirst(), "dat");
        read(bid + "/agent-sessions", token).andExpect(jsonPath("$.data[0].scoreWarning.rejected.length()").value(0));
    }

    @Test
    void dauVaoSaiThiBaoLoi() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);

        mvc.perform(json(bid + "/agent-sessions", "{\"kind\":\"SCORE\"}").header("Authorization", token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("unknown_kind"));
        mvc.perform(json(bid + "/agent-sessions", "{}").header("Authorization", token))
                .andExpect(status().isBadRequest());
        aiStarts(waiting("finance", "CAPABILITY"));
        var session = "/api/v1/agent-sessions/" + idOf(open(bid, token));
        reply(session, token, "DELETE").andExpect(status().isBadRequest());
        verify(aiClient, never()).replyAgentRun(any(), any(), anyString(), any(), any());
    }

    @Test
    void nhatKyCuaPhienChiCongTyMinhDocDuocVaHoiTuDongDaCo() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        confirmAll(extract(token, true), token);
        aiStarts(waiting("finance", "CAPABILITY"));
        var id = UUID.fromString(idOf(open(bid, token)));
        var line = new AgentEventsView.Event(
                8, java.time.Instant.parse("2027-01-02T01:00:00Z"), "finance", "STEP_STARTED",
                "Tài chính bắt đầu viết bản nháp.", java.util.Map.of("step", "WRITE"));
        when(aiClient.getAgentEvents(eq(id), any(), eq(7L), eq(AgentEventsView.class)))
                .thenReturn(new AgentEventsView(List.of(line), 8));
        var events = "/api/v1/agent-sessions/" + id + "/events";

        read(events + "?after=7", token)
                .andExpect(jsonPath("$.data.next").value(8))
                .andExpect(jsonPath("$.data.events[0].actor").value("finance"))
                .andExpect(jsonPath("$.data.events[0].kind").value("STEP_STARTED"))
                .andExpect(jsonPath("$.data.events[0].text").value("Tài chính bắt đầu viết bản nháp."))
                .andExpect(jsonPath("$.data.events[0].data.step").value("WRITE"));

        read(events, register(newEmail())).andExpect(status().isNotFound());
        read(events + "?after=-1", token).andExpect(status().isBadRequest());
        verify(aiClient, times(1)).getAgentEvents(any(), any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    // ---- hàm dùng chung ----

    /** Trang 1 có ngưỡng, và có nhóm khi grouped. Trang 3 không bao giờ có nhóm, như HSMT ngắn. */
    private String extract(String token, boolean grouped) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Doanh thu", ">= 5 tỷ", 1, "Doanh thu tối thiểu", "Gây loại",
                        "avg_revenue", ">=", new BigDecimal("5000000000"), "VND", grouped ? GROUP : null,
                        true, null),
                new ExtractedRequirement("Bảo lãnh dự thầu", ">= 150 ngày", 3, "Hiệu lực 150 ngày", "Gây loại"))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        return location;
    }

    private List<String> confirmAll(String location, String token) throws Exception {
        List<String> ids = JsonPath.read(
                read(location, token).andReturn().getResponse().getContentAsString(), "$.data.requirements[*].id");
        for (var id : ids) {
            var confirm = json(patch("/api/v1/requirements/" + id), "{\"confirmed\":true}");
            mvc.perform(confirm.header("Authorization", token)).andExpect(status().isOk());
        }
        return ids;
    }

    private void score(String token, String requirementId, String result) throws Exception {
        var row = new ScoreRow(requirementId, result, "gay_loai", "Doanh thu 4 tỷ, yêu cầu từ 5 tỷ", 1, List.of());
        when(aiClient.score(anyString(), anyList(), anyList()))
                .thenReturn(new ScoreResult(TENDER_ID.toString(), List.of(row), "chua_nop_duoc"));
        var body = "{\"dossier_id\":\"%s\"}".formatted(TENDER_ID);
        mvc.perform(json("/api/v1/score", body).header("Authorization", token)).andExpect(status().isOk());
    }

    /** ai-service nhận lượt chạy dưới đúng mã backend gửi, và trả các task đã cho. */
    private void aiStarts(AgentRunView.Task... tasks) {
        when(aiClient.startAgentRun(any(), eq(AgentRunView.class))).thenAnswer(call -> {
            AgentRunStart start = call.getArgument(0);
            started.add(start);
            return view(start.runId(), false, "DECISION", tasks);
        });
    }

    private ResultActions open(String bid, String token) throws Exception {
        return mvc.perform(json(bid + "/agent-sessions", DRAFT_KIND).header("Authorization", token));
    }

    private ResultActions reply(String session, String token, String action) throws Exception {
        var body = "{\"agent\":\"finance\",\"action\":\"%s\",\"version\":1}".formatted(action);
        return mvc.perform(json(session + "/replies", body).header("Authorization", token));
    }

    private static String idOf(ResultActions opened) throws Exception {
        return JsonPath.read(opened.andReturn().getResponse().getContentAsString(), "$.data.id");
    }

    private static AgentRunView view(UUID id, boolean busy, String interaction, AgentRunView.Task... tasks) {
        var plan = new AgentRunView.Plan(
                List.of(new AgentRunView.Assignment("finance", "Viết theo hướng cần bổ sung")),
                List.of(new AgentRunView.Skip("people", "Không có yêu cầu nhân sự", 0)), false);
        var summary = new AgentRunView.Summary("Một phần chờ duyệt.", List.of("Xem bản nháp rồi duyệt"), false);
        return new AgentRunView(id, UUID.randomUUID(), AiMode.MOCK, busy, interaction, List.of(tasks), plan, summary);
    }

    private static AgentRunView.Task waiting(String agent, String section) {
        return task(agent, section, "WAITING_USER", "Bản của " + agent, "DECISION", DECIDE, null);
    }

    private static AgentRunView.Task running(String agent, String section) {
        return task(agent, section, "RUNNING", null, "NONE", List.of(), "WRITE");
    }

    private static AgentRunView.Task approved(String agent, String section) {
        return task(agent, section, "DONE", "Bản của " + agent, "NONE", List.of(), null);
    }

    private static AgentRunView.Task task(
            String agent, String section, String status, String draft, String interaction, List<String> actions,
            String step) {
        return new AgentRunView.Task(
                agent, section, status, 1, draft, List.of(new CitationData(20, "Doanh thu tối thiểu")), List.of(),
                List.of(), null, null, interaction, actions, step,
                List.of(new AgentRunView.Consult(
                        "finance", "CONTRACT", "Hợp đồng lớn nhất?", "ANSWERED", "1,2 tỷ", "Tài chính có dữ liệu")));
    }
}
