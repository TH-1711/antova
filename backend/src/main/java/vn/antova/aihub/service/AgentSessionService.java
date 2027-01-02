package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.AgentReply;
import vn.antova.aihub.dto.AgentReplyRequest;
import vn.antova.aihub.dto.AgentRunStart;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.dto.AgentSessionPrepared;
import vn.antova.aihub.dto.AgentSessionRequest;
import vn.antova.aihub.dto.AgentSessionResponse;
import vn.antova.aihub.dto.AgentSessionResponse.Rejected;
import vn.antova.aihub.dto.AgentSessionResponse.ScoreWarning;
import vn.antova.aihub.dto.BidContext;
import vn.antova.aihub.dto.LossCasesNeeded;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.ScoreInput;
import vn.antova.aihub.entity.AgentSession;
import vn.antova.aihub.entity.AgentSessionKind;
import vn.antova.aihub.logic.AgentSessionLogic;
import vn.antova.aihub.logic.DossierScoreLogic;
import vn.antova.aihub.logic.DraftLogic;
import vn.antova.aihub.logic.InfoRequestLogic;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.DossierLockService;

/**
 * Phiên làm việc với đội agent. Trạng thái từng agent nằm ở ai-service: service này chỉ giữ mã phiên theo công
 * ty, gom dữ liệu để mở lượt chạy, và lưu phần hồ sơ người dùng đã duyệt. Controller gọi ai-service ở giữa các
 * hàm của lớp này, ngoài transaction.
 */
@Service
@Transactional
public class AgentSessionService {

    private static final List<String> TEAM = List.of("finance", "technical", "people", "legal");
    private static final String FAILED = "khong_dat";
    private static final String REJECTS = "gay_loai";

    private final AgentSessionLogic sessionLogic;
    private final DraftLogic draftLogic;
    private final DossierScoreLogic scoreLogic;
    private final InfoRequestLogic requestLogic;
    private final BidContextService bidContextService;
    private final BidService bidService;
    private final ScoreService scoreService;
    private final DossierLockService lockService;
    private final ApplicationEventPublisher events;

    public AgentSessionService(
            AgentSessionLogic sessionLogic, DraftLogic draftLogic, DossierScoreLogic scoreLogic,
            InfoRequestLogic requestLogic, BidContextService bidContextService, BidService bidService,
            ScoreService scoreService, DossierLockService lockService, ApplicationEventPublisher events) {
        this.sessionLogic = sessionLogic;
        this.draftLogic = draftLogic;
        this.scoreLogic = scoreLogic;
        this.requestLogic = requestLogic;
        this.bidContextService = bidContextService;
        this.bidService = bidService;
        this.scoreService = scoreService;
        this.lockService = lockService;
        this.events = events;
    }

    /**
     * Gói đang có phiên mở thì dùng lại phiên đó. Phiên mở mà ai-service chưa nhận (lần trước mất kết nối)
     * thì gửi lại đúng mã cũ, nên không có lượt chạy thứ hai.
     */
    public AgentSessionPrepared prepare(CurrentUser user, UUID bidId, AgentSessionRequest request) {
        var kind = parseKind(request.kind());
        lockService.requireUnlocked(user, bidId);
        var context = bidContextService.get(user, bidId);
        var open = sessionLogic.findOpen(user.companyId(), bidId, kind);
        if (open.isPresent() && open.get().isStarted()) {
            return new AgentSessionPrepared(open.get().getId(), null);
        }
        var confirmed = context.requirements().stream().filter(RequirementResponse::confirmed).toList();
        var grouped = confirmed.stream().filter(r -> r.group() != null).toList();
        if (grouped.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_grouped_requirement",
                    "Chưa có yêu cầu nào đã xác nhận và đã được xếp nhóm. Trích lại HSMT ở chế độ đầy đủ, "
                            + "xác nhận yêu cầu rồi quay lại.");
        }
        var session = open.orElseGet(() -> sessionLogic.open(
                user.companyId(), bidId, kind, confirmed.size() - grouped.size()));
        var score = scoreService.input(user, context.tender().id(), false);
        return new AgentSessionPrepared(
                session.getId(), startOf(user, session, context, grouped, request.agents(), score));
    }

    public void started(CurrentUser user, UUID id, AiMode mode) {
        sessionLogic.started(user.companyId(), id, mode);
    }

    /** ai-service từ chối mở lượt chạy. */
    public void discard(CurrentUser user, UUID id) {
        sessionLogic.discard(user.companyId(), id);
    }

    /** Phiên chưa được ai-service nhận thì chưa có task nào để xem. */
    @Transactional(readOnly = true)
    public AgentSessionResponse get(CurrentUser user, UUID id) {
        return toResponse(sessionLogic.get(user.companyId(), id), null);
    }

    /** Danh sách không gọi ai-service, nên không có task. Frontend đọc từng phiên để xem chi tiết. */
    @Transactional(readOnly = true)
    public List<AgentSessionResponse> list(CurrentUser user, UUID bidId, String kind) {
        bidService.get(user, bidId);
        return sessionLogic.list(user.companyId(), bidId, parseKind(kind)).stream()
                .map(session -> toResponse(session, null))
                .toList();
    }

    /** Trả lời chỉ gửi được cho phiên còn mở của công ty mình. Giờ đóng thầu và đầu vào chấm lấy mới mỗi lần. */
    public AgentReply reply(CurrentUser user, UUID id, AgentReplyRequest request) {
        var session = sessionLogic.get(user.companyId(), id);
        if (!session.isOpen() || !session.isStarted()) {
            throw new ApiException(HttpStatus.CONFLICT, "agent_state_changed",
                    "Phiên này không còn nhận trả lời. Tải lại trang để xem trạng thái mới.");
        }
        lockService.requireUnlocked(user, session.getBidId());
        var tender = bidService.get(user, session.getBidId()).tender();
        var text = request.text() == null ? "" : request.text();
        return new AgentReply(
                request.action(), request.version(), text, request.acceptsProblems(), tender.closingAt(),
                scoreService.input(user, tender.id(), false));
    }

    /**
     * Ghép ảnh chụp của ai-service vào phiên. Phần người dùng đã duyệt được lưu vào bảng draft ở đây, kể cả lưu
     * bù cho lần trước bị hỏng. Phiên không còn việc gì thì đóng, để gói mở được phiên mới. Hồ sơ đang khóa thì
     * chưa lưu và chưa đóng: lần đọc sau khi mở khóa lưu bù. Agent nào đang chờ người trả lời thì có một việc cần
     * bổ sung, và việc tự đóng khi agent không còn chờ.
     */
    public AgentSessionResponse snapshot(CurrentUser user, UUID id, AgentRunView run) {
        var session = sessionLogic.get(user.companyId(), id);
        if (session.isOpen() && lockService.isUnlocked(user, session.getBidId())) {
            keepApproved(session, run);
        }
        requestLogic.sync(session, run);
        return toResponse(session, run);
    }

    private void keepApproved(AgentSession session, AgentRunView run) {
        for (var task : run.tasks()) {
            if (task.isApproved()) {
                draftLogic.saveApproved(session.getCompanyId(), session.getBidId(), session.getId(), task.section(),
                        run.mode(), task.draft(), task.citations());
            }
        }
        if (run.isFinished()) {
            session.close();
        }
    }

    /** ai-service đã nhận trả lời cho agent này: việc đang mở của nó được ghi là do người này trả lời. */
    public AgentSessionResponse replied(CurrentUser user, UUID id, String agent, AgentRunView run) {
        requestLogic.answered(user.companyId(), id, agent, user.userId());
        return snapshot(user, id, run);
    }

    private AgentRunStart startOf(
            CurrentUser user, AgentSession session, BidContext context, List<RequirementResponse> grouped,
            List<String> agents, ScoreInput score) {
        var closingAt = context.tender().closingAt();
        if (closingAt == null) {
            throw new ApiException(HttpStatus.CONFLICT, "no_closing_time",
                    "Gói này chưa có giờ đóng thầu nên agent chưa soạn được.");
        }
        var requirements = grouped.stream()
                .map(r -> new AgentRunStart.Requirement(
                        r.id(), r.group(), r.name(), r.condition(), r.page(), r.quote()))
                .toList();
        var lessons = LossCasesNeeded.toWrite(user, context.tender(), grouped);
        events.publishEvent(lessons);
        return new AgentRunStart(
                session.getId(), user.companyId(), session.getBidId(), closingAt,
                agents == null || agents.isEmpty() ? TEAM : agents, context.tender(), requirements,
                context.capabilities(), score, lessons.cases());
    }

    private AgentSessionResponse toResponse(AgentSession session, AgentRunView run) {
        return new AgentSessionResponse(
                session.getId(), session.getBidId(), session.getKind().name(),
                session.getAiMode() == null ? null : session.getAiMode().name(), session.isOpen(),
                run != null && run.busy(), run == null ? null : run.interaction(), session.getSkippedRequirements(),
                warningOf(session), run == null ? List.of() : run.tasks(), run == null ? null : run.plan(),
                run == null ? null : run.summary(), session.getCreatedAt());
    }

    /** Đọc từ lần chấm gần nhất đã lưu, không chấm lại. Chưa chấm lần nào thì không có gì để cảnh báo. */
    private ScoreWarning warningOf(AgentSession session) {
        if (!scoreLogic.isScored(session.getCompanyId(), session.getBidId())) {
            return null;
        }
        var rejected = scoreLogic.checks(session.getCompanyId(), session.getBidId()).stream()
                .filter(check -> FAILED.equals(check.getStatus()) && REJECTS.equals(check.getSeverity()))
                .map(check -> new Rejected(check.getRequirementId(), check.getReason(), check.getPage()))
                .toList();
        var scoredAt = scoreLogic.get(session.getCompanyId(), session.getBidId()).getScoredAt();
        return new ScoreWarning(scoredAt, rejected);
    }

    private static AgentSessionKind parseKind(String kind) {
        if (AgentSessionKind.DRAFT.name().equals(kind)) {
            return AgentSessionKind.DRAFT;
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_kind", "Loại phiên này chưa được hỗ trợ.");
    }
}
