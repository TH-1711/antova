package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.CasesUsed;
import vn.antova.aihub.dto.CitationData;
import vn.antova.aihub.dto.LossCasesNeeded;
import vn.antova.aihub.dto.QuestionAsked;
import vn.antova.aihub.dto.QuestionResponse;
import vn.antova.aihub.entity.Citation;
import vn.antova.aihub.entity.Question;
import vn.antova.aihub.logic.QuestionLogic;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;

@Service
@Transactional
public class QuestionService {

    private final QuestionLogic questionLogic;
    private final BidContextService bidContextService;
    private final DocumentService documentService;
    private final ApplicationEventPublisher events;

    public QuestionService(
            QuestionLogic questionLogic,
            BidContextService bidContextService,
            DocumentService documentService,
            ApplicationEventPublisher events) {
        this.questionLogic = questionLogic;
        this.bidContextService = bidContextService;
        this.documentService = documentService;
        this.events = events;
    }

    /** Đang trả lời đúng câu này thì trả lại lần đó. Đang trả lời câu khác thì logic báo 409. */
    public QuestionResponse ask(CurrentUser user, UUID bidId, String text) {
        var context = bidContextService.get(user, bidId);
        var running = questionLogic.findRunning(user.companyId(), bidId)
                .filter(q -> q.getText().equals(text.strip()));
        if (running.isPresent()) {
            return toResponse(running.get());
        }
        var question = questionLogic.start(user.companyId(), bidId, text);
        var pages = documentService.pages(user, context.tender().id());
        var lessons = new LossCasesNeeded(user, context.tender().category());
        events.publishEvent(lessons);
        events.publishEvent(new QuestionAsked(
                question.getId(), user.companyId(), question.getText(), context, pages, lessons.cases(), lessons.caseIds()));
        return toResponse(question);
    }

    @Transactional(readOnly = true)
    public QuestionResponse get(CurrentUser user, UUID id) {
        return toResponse(questionLogic.get(user.companyId(), id));
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> list(CurrentUser user, UUID bidId) {
        return toResponses(questionLogic.list(user.companyId(), bidId));
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(
            UUID id, AiMode mode, boolean found, String answer, List<CitationData> citations, CasesUsed cases,
            String explanation) {
        questionLogic.complete(id, mode, found, answer, citations, cases, explanation);
    }

    /** Job gọi khi AI lỗi. reason trống khi không có lời giải thích cho người dùng. */
    public void fail(UUID id, String reason) {
        questionLogic.fail(id, reason);
    }

    private QuestionResponse toResponse(Question question) {
        var citations = questionLogic.citationsOf(List.of(question.getId()));
        return toResponse(question, citations.getOrDefault(question.getId(), List.of()), question.getExplanation());
    }

    private List<QuestionResponse> toResponses(List<Question> questions) {
        var citations = questionLogic.citationsOf(questions.stream().map(Question::getId).toList());
        // Giao diện hỏi lại danh sách liên tục, phần giải thích lớn chỉ trả khi đọc từng bản ghi.
        return questions.stream()
                .map(q -> toResponse(q, citations.getOrDefault(q.getId(), List.of()), null))
                .toList();
    }

    private static QuestionResponse toResponse(Question q, List<Citation> citations, String explanation) {
        return new QuestionResponse(
                q.getId(), q.getBidId(), q.getText(), q.getStatus().name(),
                q.getAiMode() == null ? null : q.getAiMode().name(), q.getFailureReason(), q.getAnswer(),
                citations.stream().map(c -> new CitationData(c.getPageNumber(), c.getQuote())).toList(),
                q.getCreatedAt(), explanation);
    }
}
