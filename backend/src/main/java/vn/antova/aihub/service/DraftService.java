package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.dto.DraftRequested;
import vn.antova.aihub.dto.DraftResponse;
import vn.antova.aihub.dto.DraftReviewRequest;
import vn.antova.aihub.dto.LossCasesNeeded;
import vn.antova.aihub.entity.Citation;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftKind;
import vn.antova.aihub.logic.DossierItemLogic;
import vn.antova.aihub.logic.DraftLogic;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.DossierLockService;

@Service
@Transactional
public class DraftService {

    private final DraftLogic draftLogic;
    private final BidContextService bidContextService;
    private final DossierLockService lockService;
    private final ApprovalService approvalService;
    private final ApplicationEventPublisher events;
    private final DossierItemLogic itemLogic;

    public DraftService(
            DraftLogic draftLogic,
            BidContextService bidContextService,
            DossierLockService lockService,
            ApprovalService approvalService,
            ApplicationEventPublisher events,
            DossierItemLogic itemLogic) {
        this.draftLogic = draftLogic;
        this.bidContextService = bidContextService;
        this.lockService = lockService;
        this.approvalService = approvalService;
        this.events = events;
        this.itemLogic = itemLogic;
    }

    /** Đang soạn đúng mục này thì trả lại lần đó. Đang soạn mục khác thì logic báo 409. */
    public DraftResponse request(CurrentUser user, UUID bidId, String kind) {
        lockService.requireUnlocked(user, bidId);
        var context = bidContextService.get(user, bidId);
        var running = draftLogic.findRunning(user.companyId(), bidId).filter(d -> d.getKind().name().equals(kind));
        if (running.isPresent()) {
            return toResponse(running.get());
        }
        var draft = draftLogic.start(user.companyId(), bidId, kind, context);
        // Gói có danh mục thì đơn dự thầu vào đúng mục của nó.
        if ("COVER_LETTER".equals(kind)) {
            itemLogic.list(user.companyId(), bidId).stream()
                    .filter(i -> i.getDraftKind() == DraftKind.COVER_LETTER)
                    .findFirst()
                    .ifPresent(i -> draft.place(i.getId()));
        }
        // Bài học chỉ là gợi ý cho AI, không thành căn cứ của bản nháp.
        var lessons = LossCasesNeeded.toWrite(user, context.tender(), context.requirements());
        events.publishEvent(lessons);
        events.publishEvent(new DraftRequested(draft.getId(), kind, context, lessons.cases()));
        return toResponse(draft);
    }

    @Transactional(readOnly = true)
    public DraftResponse get(CurrentUser user, UUID id) {
        return toResponse(draftLogic.get(user.companyId(), id));
    }

    @Transactional(readOnly = true)
    public List<DraftResponse> list(CurrentUser user, UUID bidId) {
        return toResponses(draftLogic.list(user.companyId(), bidId));
    }

    public DraftResponse review(CurrentUser user, UUID id, DraftReviewRequest request) {
        lockService.requireUnlocked(user, draftLogic.get(user.companyId(), id).getBidId());
        var draft = draftLogic.review(user.companyId(), id, request.approved(), request.note());
        if (request.approved()) {
            approvalService.recordDraft(user, draft);
        }
        return toResponse(draft);
    }

    /** Kết quả task đã được Bid Manager duyệt trở thành bản đã duyệt của mục, tính luôn vào cổng duyệt. */
    public void accept(
            CurrentUser user, UUID bidId, String kind, UUID itemId, AiMode mode, String content,
            List<CitationData> citations) {
        lockService.requireUnlocked(user, bidId);
        var context = bidContextService.get(user, bidId);
        var draft = draftLogic.start(user.companyId(), bidId, kind, context);
        draft.place(itemId);
        draftLogic.complete(draft.getId(), mode, content, citations);
        draftLogic.review(user.companyId(), draft.getId(), true, "");
        approvalService.recordDraft(user, draft);
    }

    /** Bỏ nội dung khỏi một mục, khi task soạn nó đã chuyển sang mục khác. */
    public void clearItem(CurrentUser user, UUID bidId, UUID itemId) {
        lockService.requireUnlocked(user, bidId);
        draftLogic.clearItem(user.companyId(), bidId, itemId);
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(UUID id, AiMode mode, String content, List<CitationData> citations) {
        draftLogic.complete(id, mode, content, citations);
    }

    /** Job gọi khi AI lỗi. reason trống khi không có lời giải thích cho người dùng. */
    public void fail(UUID id, String reason) {
        draftLogic.fail(id, reason);
    }

    private DraftResponse toResponse(Draft draft) {
        return toResponses(List.of(draft)).getFirst();
    }

    private List<DraftResponse> toResponses(List<Draft> drafts) {
        var citations = draftLogic.citationsOf(drafts.stream().map(Draft::getId).toList());
        return drafts.stream().map(d -> toResponse(d, citations.getOrDefault(d.getId(), List.of()))).toList();
    }

    private static DraftResponse toResponse(Draft d, List<Citation> citations) {
        return new DraftResponse(
                d.getId(), d.getBidId(), d.getKind().name(), d.getDossierItemId(), d.getStatus().name(),
                d.getAiMode() == null ? null : d.getAiMode().name(), d.getFailureReason(), d.getContent(),
                citations.stream().map(c -> new CitationData(c.getPageNumber(), c.getQuote())).toList(),
                d.getReview().name(), d.getReviewNote(), d.getCreatedAt());
    }
}
