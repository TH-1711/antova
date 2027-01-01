package vn.antova.aihub.service;

import java.time.Instant;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.aihub.dto.DocumentChange;
import vn.antova.aihub.dto.ExtractionOutcome;
import vn.antova.aihub.dto.ExtractionProgressResponse;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.dto.ExtractionResponse;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.logic.ExtractionLogic;
import vn.antova.aihub.logic.ExtractionRunLogic;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.TenderService;

@Service
@Transactional
public class ExtractionService {

    /** Job không được gọi thẳng logic, nên lấy giới hạn qua đây. */
    public static final int MAX_ATTEMPTS = ExtractionRunLogic.MAX_ATTEMPTS;

    private final ExtractionLogic extractionLogic;
    private final ExtractionRunLogic runLogic;
    private final TenderService tenderService;
    private final DocumentService documentService;
    private final ApplicationEventPublisher events;

    private final JsonMapper json;

    public ExtractionService(
            ExtractionLogic extractionLogic,
            ExtractionRunLogic runLogic,
            TenderService tenderService,
            DocumentService documentService,
            ApplicationEventPublisher events,
            JsonMapper json) {
        this.json = json;
        this.extractionLogic = extractionLogic;
        this.runLogic = runLogic;
        this.tenderService = tenderService;
        this.documentService = documentService;
        this.events = events;
    }

    /** Người dùng tự bấm: đọc lại cả HSMT. */
    public ExtractionResponse request(CurrentUser user, UUID tenderId) {
        return start(user, tenderId, false);
    }

    private ExtractionResponse start(CurrentUser user, UUID tenderId, boolean onlyChanges) {
        var tender = tenderService.get(tenderId);
        var running = extractionLogic.findRunning(user.companyId(), tenderId);
        if (running.isPresent()) {
            return toResponse(running.get());
        }
        var content = documentService.content(user, tenderId);
        var extraction = extractionLogic.start(user.companyId(), tenderId, content);
        enqueue(user, extraction.getId(), tenderId, tender.code(), onlyChanges);
        return toResponse(extraction);
    }

    /**
     * Lưu HSMT thì tự trích, chỉ đọc lại mục đã đổi so với lần trích trước. Lần trước bị lỗi thì thôi, để không gọi AI lặp khi nó đang hỏng. Người dùng tự
     * bấm trích lại.
     */
    public void requestAfterSave(CurrentUser user, UUID tenderId) {
        var latest = extractionLogic.list(user.companyId(), tenderId).stream().findFirst();
        if (latest.map(e -> e.getStatus() == ExtractionStatus.FAILED).orElse(false)) {
            return;
        }
        // TODO(REL-01): đang trích bản cũ thì bản vừa lưu chưa được đọc, người dùng phải bấm trích lại.
        start(user, tenderId, true);
    }

    /** Gọi khi có người hỏi trạng thái: việc bị bỏ dở (ví dụ backend tắt giữa chừng) được chạy lại. */
    public void resumeAbandoned(CurrentUser user, UUID tenderId) {
        runLogic.claimAbandoned(user.companyId(), tenderId)
                .ifPresent(e -> enqueue(user, e.getId(), tenderId, tenderService.get(tenderId).code(), true));
    }

    /** Tiến độ của lần trích mới nhất. */
    @Transactional(readOnly = true)
    public ExtractionProgressResponse progress(CurrentUser user, UUID tenderId) {
        return extractionLogic.list(user.companyId(), tenderId).stream()
                .findFirst()
                .map(e -> new ExtractionProgressResponse(
                        e.getId(), e.getStatus().name(), e.getStep().name(), e.getStep().percent(),
                        e.getFailureReason()))
                .orElseGet(ExtractionProgressResponse::none);
    }

    @Transactional(readOnly = true)
    public ExtractionResponse get(CurrentUser user, UUID id) {
        return toResponse(extractionLogic.get(user.companyId(), id));
    }

    @Transactional(readOnly = true)
    public List<ExtractionResponse> list(CurrentUser user, UUID tenderId) {
        return toResponses(extractionLogic.list(user.companyId(), tenderId));
    }

    /** Job gọi trước khi gọi AI. Trống thì job bỏ qua. */
    public OptionalInt begin(UUID extractionId) {
        return runLogic.begin(extractionId);
    }

    /** Job gọi trước khi chạy lại sau một lỗi tạm thời. */
    public OptionalInt retry(UUID extractionId, int attempt) {
        return runLogic.retry(extractionId, attempt);
    }

    /** Job gọi khi đã có kết quả, trước khi lưu. */
    public boolean saving(UUID extractionId, int attempt) {
        return runLogic.saving(extractionId, attempt);
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(UUID extractionId, ExtractionOutcome outcome) {
        var changes = outcome.changes() == null ? null : json.writeValueAsString(outcome.changes());
        extractionLogic.complete(extractionId, outcome, changes);
    }

    /** Job gọi khi AI lỗi. reason trống khi không có lời giải thích cho người dùng. */
    public void fail(UUID extractionId, String reason) {
        extractionLogic.fail(extractionId, reason);
    }

    /** Yêu cầu mới nhất đã trích, làm căn cứ cho các bước AI sau. */
    @Transactional(readOnly = true)
    public List<RequirementResponse> latestRequirements(CurrentUser user, UUID tenderId) {
        return extractionLogic.latestRequirements(user.companyId(), tenderId).stream()
                .map(RequirementService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean readAgainAfter(CurrentUser user, UUID tenderId, Instant moment) {
        return extractionLogic.readAgainAfter(user.companyId(), tenderId, moment);
    }

    /** Job nhận sự kiện sau khi transaction này commit. */
    private void enqueue(CurrentUser user, UUID extractionId, UUID tenderId, String tenderCode, boolean onlyChanges) {
        var pages = documentService.pages(user, tenderId);
        var previous = onlyChanges
                ? extractionLogic.previousReading(user.companyId(), tenderId).orElse(null)
                : null;
        events.publishEvent(new ExtractionRequested(extractionId, tenderCode, pages, previous));
    }

    private ExtractionResponse toResponse(Extraction extraction) {
        return toResponses(List.of(extraction)).getFirst();
    }

    private List<ExtractionResponse> toResponses(List<Extraction> extractions) {
        var requirements = extractionLogic.requirementsOf(extractions.stream().map(Extraction::getId).toList());
        return extractions.stream()
                .map(e -> toResponse(e, requirements.getOrDefault(e.getId(), List.of())))
                .toList();
    }

    private ExtractionResponse toResponse(Extraction e, List<Requirement> items) {
        var requirements = items.stream().map(RequirementService::toResponse).toList();
        var mode = e.getAiMode() == null ? null : e.getAiMode().name();
        return new ExtractionResponse(
                e.getId(), e.getTenderId(), e.getStatus().name(), mode, e.getFailureReason(), e.getCreatedAt(),
                requirements, e.getStep().name(), e.getStep().percent(), changesOf(e));
    }

    private List<DocumentChange> changesOf(Extraction e) {
        return e.getChanges() == null
                ? null
                : List.of(json.readValue(e.getChanges(), DocumentChange[].class));
    }
}
