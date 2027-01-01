package vn.antova.aihub.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.ScoreTurnAsked;
import vn.antova.aihub.dto.ScoreTurnProposal;
import vn.antova.aihub.dto.ScoreTurnRequested;
import vn.antova.aihub.dto.ScoreTurnResponse;
import vn.antova.aihub.entity.ScoreTurn;
import vn.antova.aihub.logic.ScoreTurnLogic;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.BidService;

@Service
@Transactional
public class ScoreTurnService {

    private final ScoreTurnLogic turnLogic;
    private final BidService bidService;
    private final ScoreService scoreService;
    private final ExtractionService extractionService;
    private final ApplicationEventPublisher events;

    public ScoreTurnService(
            ScoreTurnLogic turnLogic, BidService bidService, ScoreService scoreService,
            ExtractionService extractionService, ApplicationEventPublisher events) {
        this.turnLogic = turnLogic;
        this.bidService = bidService;
        this.scoreService = scoreService;
        this.extractionService = extractionService;
        this.events = events;
    }

    /** Đang chạy đúng tin này thì trả lại lượt đó. Đang chạy tin khác thì logic báo 409. */
    public ScoreTurnResponse create(CurrentUser user, UUID bidId, String message) {
        var tenderId = bidService.get(user, bidId).tender().id();
        var running = turnLogic.findRunning(user.companyId(), bidId)
                .filter(turn -> turn.getMessage().equals(message));
        if (running.isPresent()) {
            return toResponse(running.get());
        }
        var input = scoreService.input(user, tenderId, false);
        turnLogic.requireConfirmed(input.requirements());
        var history = turnLogic.history(user.companyId(), bidId).stream()
                .map(turn -> new ScoreTurnRequested.Exchange(turn.getMessage(), turn.getReply()))
                .toList();
        var details = extractionService.latestRequirements(user, tenderId).stream()
                .filter(RequirementResponse::confirmed)
                .map(r -> new ScoreTurnRequested.Detail(r.id(), r.name(), r.condition(), r.page(), r.quote()))
                .toList();
        var turn = turnLogic.start(user.companyId(), bidId, message);
        events.publishEvent(new ScoreTurnRequested(turn.getId(), input, details, history, message));
        return toResponse(turn);
    }

    @Transactional(readOnly = true)
    public ScoreTurnResponse get(CurrentUser user, UUID id) {
        return toResponse(turnLogic.get(user.companyId(), id));
    }

    @Transactional(readOnly = true)
    public List<ScoreTurnResponse> list(CurrentUser user, UUID bidId) {
        bidService.get(user, bidId);
        return turnLogic.list(user.companyId(), bidId).stream().map(ScoreTurnService::toResponse).toList();
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(
            UUID id, AiMode mode, String reply, ScoreTurnProposal proposal, ScoreTurnAsked asked,
            Collection<UUID> sentRequirements) {
        turnLogic.complete(id, mode, reply, proposal, asked, sentRequirements);
    }

    /** Job gọi khi AI lỗi. reason trống khi không có lời giải thích cho người dùng. */
    public void fail(UUID id, String reason) {
        turnLogic.fail(id, reason);
    }

    private static ScoreTurnResponse toResponse(ScoreTurn t) {
        var proposal = t.getProposedField() == null
                ? null
                : new ScoreTurnProposal(t.getProposedField(), t.getProposedValue(), t.getProposedUnit());
        var asked = t.getAskedRequirementId() == null
                ? null
                : new ScoreTurnAsked(t.getAskedRequirementId().toString(), t.getAskedField());
        return new ScoreTurnResponse(
                t.getId(), t.getBidId(), t.getMessage(), t.getStatus().name(),
                t.getAiMode() == null ? null : t.getAiMode().name(), t.getFailureReason(), t.getReply(),
                proposal, asked, t.getCreatedAt());
    }
}
