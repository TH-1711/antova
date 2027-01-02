package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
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
import jakarta.validation.constraints.PositiveOrZero;
import vn.antova.aihub.dto.AgentEventsView;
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

    /**
     * Trả 202 ngay. Gói đang có phiên mở thì trả lại phiên đó, không mở phiên thứ hai. Phiên mở mà ai-service
     * không còn lượt chạy thì không làm tiếp được nữa, nên đóng nó rồi mở phiên mới, trừ phiên dùng AI thật.
     */
    @PostMapping("/bids/{bidId}/agent-sessions")
    public ResponseEntity<DataResponse<AgentSessionResponse>> open(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId,
            @Valid @RequestBody AgentSessionRequest request) {
        var user = CurrentUser.from(jwt);
        var prepared = sessionService.prepare(user, bidId, request);
        var run = prepared.start() == null
                ? findRun(user, prepared.sessionId())
                : Optional.of(start(user, prepared));
        if (run.isEmpty()) {
            sessionService.replaceLost(user, prepared.sessionId());
            return open(jwt, bidId, request);
        }
        var session = sessionService.snapshot(user, prepared.sessionId(), run.get());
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
        return new DataResponse<>(findRun(user, id)
                .map(run -> sessionService.snapshot(user, id, run))
                .orElseGet(() -> sessionService.getLost(user, id)));
    }

    /**
     * Nhật ký của phiên từ sau dòng after: agent nào làm bước nào, gọi tool nào, chờ ai, ai trả lời.
     * Frontend giữ next của lần trước để chỉ nhận dòng mới.
     */
    @GetMapping("/agent-sessions/{id}/events")
    public DataResponse<AgentEventsView> events(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam(defaultValue = "0") @PositiveOrZero(message = "after không được âm.") long after) {
        var user = CurrentUser.from(jwt);
        if (sessionService.get(user, id).aiMode() == null) {
            return new DataResponse<>(new AgentEventsView(List.of(), after));
        }
        return new DataResponse<>(unlessLost(
                () -> aiClient.getAgentEvents(id, user.companyId(), after, AgentEventsView.class))
                .orElseGet(() -> new AgentEventsView(List.of(), after)));
    }

    @PostMapping("/agent-sessions/{id}/replies")
    public ResponseEntity<DataResponse<AgentSessionResponse>> reply(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody AgentReplyRequest request) {
        var user = CurrentUser.from(jwt);
        var reply = sessionService.reply(user, id, request);
        var run = aiClient.replyAgentRun(id, user.companyId(), request.agent(), reply, AgentRunView.class);
        return ResponseEntity.accepted()
                .body(new DataResponse<>(sessionService.replied(user, id, request.agent(), run)));
    }

    /**
     * Đóng phiên để gói mở được phiên mới, khi phiên không dùng được nữa hoặc người dùng muốn làm lại từ đầu.
     * Phần đã duyệt được giữ, bản nháp đang chờ duyệt thì bỏ.
     */
    @PostMapping("/agent-sessions/{id}/cancellations")
    public DataResponse<AgentSessionResponse> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = CurrentUser.from(jwt);
        var session = sessionService.get(user, id);
        if (!session.open()) {
            return new DataResponse<>(session);
        }
        var run = findRun(user, id);
        return new DataResponse<>(run.isPresent()
                ? sessionService.cancel(user, id, run.get())
                : sessionService.cancelLost(user, session));
    }

    /**
     * Trống khi ai-service báo không còn lượt chạy này, ví dụ nó khởi động lại mà không có database. Không kết
     * nối được thì vẫn là lỗi, vì khi đó chưa biết lượt chạy còn hay mất.
     */
    private static <T> Optional<T> unlessLost(Supplier<T> call) {
        try {
            return Optional.of(call.get());
        } catch (ApiException e) {
            if (e.status() == HttpStatus.NOT_FOUND) {
                return Optional.empty();
            }
            throw e;
        }
    }

    private Optional<AgentRunView> findRun(CurrentUser user, UUID id) {
        return unlessLost(() -> aiClient.getAgentRun(id, user.companyId(), AgentRunView.class));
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
        sessionService.started(user, prepared, run.mode());
        return run;
    }
}
