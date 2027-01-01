package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.aihub.dto.AgentReplyRequest;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.dto.AgentSessionPrepared;
import vn.antova.aihub.dto.AgentSessionRequest;
import vn.antova.aihub.dto.AgentSessionResponse;
import vn.antova.aihub.service.AgentSessionService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.common.web.DataResponse;

/**
 * Phiên làm việc với đội agent soạn hồ sơ. Agent chạy nền bên ai-service, nên ba lệnh gọi sang đó đều trả
 * ngay và controller gọi thẳng AiClient, giữa các transaction của service.
 */
@RestController
@RequestMapping("/api/v1")
public class AgentSessionController {

    private final AgentSessionService sessionService;
    private final AiClient aiClient;

    public AgentSessionController(AgentSessionService sessionService, AiClient aiClient) {
        this.sessionService = sessionService;
        this.aiClient = aiClient;
    }

    /** Trả 202 ngay. Gói đang có phiên mở thì trả lại phiên đó, không mở phiên thứ hai. */
    @PostMapping("/bids/{bidId}/agent-sessions")
    public ResponseEntity<DataResponse<AgentSessionResponse>> open(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody AgentSessionRequest request) {
        var user = CurrentUser.from(jwt);
        var prepared = sessionService.prepare(user, bidId, request);
        var run = prepared.start() == null
                ? aiClient.getAgentRun(prepared.sessionId(), user.companyId(), AgentRunView.class)
                : start(user, prepared);
        var session = sessionService.snapshot(user, prepared.sessionId(), run);
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/agent-sessions/" + session.id()))
                .body(new DataResponse<>(session));
    }

    @GetMapping("/bids/{bidId}/agent-sessions")
    public DataResponse<List<AgentSessionResponse>> list(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @RequestParam(defaultValue = "DRAFT") String kind) {
        return new DataResponse<>(sessionService.list(CurrentUser.from(jwt), bidId, kind));
    }

    /** Frontend hỏi lại địa chỉ này khi busy là true, và đọc interaction để biết agent đang cần gì. */
    @GetMapping("/agent-sessions/{id}")
    public DataResponse<AgentSessionResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = CurrentUser.from(jwt);
        var session = sessionService.get(user, id);
        if (session.aiMode() == null) {
            return new DataResponse<>(session);
        }
        var run = aiClient.getAgentRun(id, user.companyId(), AgentRunView.class);
        return new DataResponse<>(sessionService.snapshot(user, id, run));
    }

    @PostMapping("/agent-sessions/{id}/replies")
    public ResponseEntity<DataResponse<AgentSessionResponse>> reply(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody AgentReplyRequest request) {
        var user = CurrentUser.from(jwt);
        var reply = sessionService.reply(user, id, request);
        var run = aiClient.replyAgentRun(id, user.companyId(), request.agent(), reply, AgentRunView.class);
        return ResponseEntity.accepted().body(new DataResponse<>(sessionService.snapshot(user, id, run)));
    }

    /**
     * ai-service từ chối thì bỏ phiên vừa tạo, để người dùng sửa rồi mở lại. Không kết nối được thì giữ phiên:
     * lần mở sau gửi lại đúng mã này, nên dù ai-service đã nhận lần trước cũng không có lượt chạy thứ hai.
     */
    private AgentRunView start(CurrentUser user, AgentSessionPrepared prepared) {
        AgentRunView run;
        try {
            run = aiClient.startAgentRun(prepared.start(), AgentRunView.class);
        } catch (AiException e) {
            throw e;
        } catch (ApiException e) {
            sessionService.discard(user, prepared.sessionId());
            throw e;
        }
        sessionService.started(user, prepared.sessionId(), run.mode());
        return run;
    }
}
