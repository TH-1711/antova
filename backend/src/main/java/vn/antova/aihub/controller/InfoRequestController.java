package vn.antova.aihub.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.dto.InfoAnswerRequest;
import vn.antova.aihub.dto.InfoRequestResponse;
import vn.antova.aihub.service.AgentSessionService;
import vn.antova.aihub.service.InfoRequestService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.common.web.PageResponse;

/**
 * Việc cần bổ sung: những chỗ agent đang chờ người của công ty trả lời. Trả lời ở đây đi cùng đường với trả
 * lời trong phiên: controller gọi AiClient giữa hai transaction của service.
 */
@RestController
@RequestMapping("/api/v1")
public class InfoRequestController {

    private final InfoRequestService requestService;
    private final AgentSessionService sessionService;
    private final AiClient aiClient;

    public InfoRequestController(
            InfoRequestService requestService, AgentSessionService sessionService, AiClient aiClient) {
        this.requestService = requestService;
        this.sessionService = sessionService;
        this.aiClient = aiClient;
    }

    /** Việc của cả công ty, mới nhất trước. status để trống là lấy mọi trạng thái. */
    @GetMapping("/info-requests")
    public PageResponse<InfoRequestResponse> list(
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int perPage) {
        return PageResponse.from(requestService.list(CurrentUser.from(jwt), status, page, perPage));
    }

    @GetMapping("/bids/{bidId}/info-requests")
    public DataResponse<List<InfoRequestResponse>> listOfBid(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        return new DataResponse<>(requestService.listOfBid(CurrentUser.from(jwt), bidId));
    }

    /** Trả 202: agent nhận câu trả lời rồi viết tiếp ở nền. Đọc phiên để xem bản nháp mới. */
    @PostMapping("/info-requests/{id}/answers")
    public ResponseEntity<DataResponse<InfoRequestResponse>> answer(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody InfoAnswerRequest request) {
        var user = CurrentUser.from(jwt);
        var prepared = requestService.prepareAnswer(user, id, request);
        var run = aiClient.replyAgentRun(
                prepared.sessionId(), user.companyId(), prepared.agent(), prepared.reply(), AgentRunView.class);
        sessionService.replied(user, prepared.sessionId(), prepared.agent(), run);
        return ResponseEntity.accepted().body(new DataResponse<>(requestService.get(user, id)));
    }
}
