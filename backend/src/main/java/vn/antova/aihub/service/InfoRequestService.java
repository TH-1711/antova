package vn.antova.aihub.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.AgentReplyRequest;
import vn.antova.aihub.dto.InfoAnswerPrepared;
import vn.antova.aihub.dto.InfoAnswerRequest;
import vn.antova.aihub.dto.InfoRequestResponse;
import vn.antova.aihub.entity.InfoRequest;
import vn.antova.aihub.entity.InfoRequestQuestion;
import vn.antova.aihub.logic.InfoRequestLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.BidService;

/**
 * Việc cần bổ sung của công ty: xem theo công ty hoặc theo gói, và trả lời từ ngoài phiên agent. Việc được ghi
 * và đóng khi backend đọc ảnh chụp phiên, xem AgentSessionService.snapshot.
 */
@Service
@Transactional
public class InfoRequestService {

    private static final String ANSWER = "ANSWER";

    private final InfoRequestLogic requestLogic;
    private final AgentSessionService sessionService;
    private final BidService bidService;

    public InfoRequestService(
            InfoRequestLogic requestLogic, AgentSessionService sessionService, BidService bidService) {
        this.requestLogic = requestLogic;
        this.sessionService = sessionService;
        this.bidService = bidService;
    }

    @Transactional(readOnly = true)
    public Page<InfoRequestResponse> list(CurrentUser user, String status, int page, int perPage) {
        var found = requestLogic.list(user.companyId(), status, page, perPage);
        var questions = requestLogic.questionsOf(found.map(InfoRequest::getId).getContent());
        return found.map(request -> toResponse(request, questions));
    }

    @Transactional(readOnly = true)
    public List<InfoRequestResponse> listOfBid(CurrentUser user, UUID bidId) {
        bidService.get(user, bidId);
        var found = requestLogic.listOfBid(user.companyId(), bidId);
        var questions = requestLogic.questionsOf(found.stream().map(InfoRequest::getId).toList());
        return found.stream().map(request -> toResponse(request, questions)).toList();
    }

    @Transactional(readOnly = true)
    public InfoRequestResponse get(CurrentUser user, UUID id) {
        var request = requestLogic.get(user.companyId(), id);
        return toResponse(request, requestLogic.questionsOf(List.of(id)));
    }

    /**
     * Việc đã đóng thì không nhận trả lời nữa. Lệnh trả lời gửi đúng số bản agent đã hỏi, nên agent đã sang bản
     * khác thì ai-service từ chối và người dùng nhận cùng mã lỗi như khi trả lời trong phiên.
     */
    public InfoAnswerPrepared prepareAnswer(CurrentUser user, UUID id, InfoAnswerRequest answer) {
        var request = requestLogic.get(user.companyId(), id);
        if (!request.isOpen()) {
            throw new ApiException(HttpStatus.CONFLICT, "agent_state_changed",
                    "Việc này không còn chờ trả lời. Tải lại trang để xem trạng thái mới.");
        }
        var reply = sessionService.reply(user, request.getAgentSessionId(),
                new AgentReplyRequest(request.getAgent(), ANSWER, request.getTaskVersion(), answer.text(), null));
        return new InfoAnswerPrepared(request.getAgentSessionId(), request.getAgent(), reply);
    }

    private static InfoRequestResponse toResponse(InfoRequest request, Map<UUID, List<InfoRequestQuestion>> questions) {
        var asked = questions.getOrDefault(request.getId(), List.of()).stream()
                .map(q -> new InfoRequestResponse.Question(q.getCapabilityKind(), q.getQuestion(), q.getPageNumber()))
                .toList();
        var askedAgents = request.getAskedAgents().isEmpty()
                ? List.<String>of() : Arrays.asList(request.getAskedAgents().split(","));
        return new InfoRequestResponse(
                request.getId(), request.getBidId(), request.getAgentSessionId(), request.getAgent(),
                request.getTaskVersion(), request.getStatus().name(), asked, askedAgents, request.getCreatedAt(),
                request.getAnsweredAt(), request.getAnsweredBy(), request.getNotifiedAt());
    }
}
