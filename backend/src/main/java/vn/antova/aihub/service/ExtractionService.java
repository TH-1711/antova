package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.dto.ExtractionResponse;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.logic.ExtractionLogic;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.AiAccess;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.TenderService;

@Service
@Transactional
public class ExtractionService {

    private final ExtractionLogic extractionLogic;
    private final TenderService tenderService;
    private final DocumentService documentService;
    private final AiAccess aiAccess;
    private final AiQuotaService aiQuotaService;
    private final ApplicationEventPublisher events;

    public ExtractionService(
            ExtractionLogic extractionLogic,
            TenderService tenderService,
            DocumentService documentService,
            AiAccess aiAccess,
            AiQuotaService aiQuotaService,
            ApplicationEventPublisher events) {
        this.extractionLogic = extractionLogic;
        this.tenderService = tenderService;
        this.documentService = documentService;
        this.aiAccess = aiAccess;
        this.aiQuotaService = aiQuotaService;
        this.events = events;
    }

    public ExtractionResponse request(CurrentUser user, UUID tenderId) {
        var tender = tenderService.get(tenderId);
        var realAiAllowed = aiAccess.check(user.companyId());
        var running = extractionLogic.findRunning(user.companyId(), tenderId);
        if (running.isPresent()) {
            return toResponse(running.get());
        }
        var extraction = extractionLogic.start(user.companyId(), tenderId);
        aiQuotaService.takeOne(user.companyId(), realAiAllowed);
        var pages = documentService.pages(user, tenderId);
        events.publishEvent(new ExtractionRequested(extraction.getId(), tender.code(), pages, realAiAllowed));
        return toResponse(extraction);
    }

    @Transactional(readOnly = true)
    public ExtractionResponse get(CurrentUser user, UUID id) {
        return toResponse(extractionLogic.get(user.companyId(), id));
    }

    @Transactional(readOnly = true)
    public List<ExtractionResponse> list(CurrentUser user, UUID tenderId) {
        return toResponses(extractionLogic.list(user.companyId(), tenderId));
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(UUID extractionId, AiMode mode, List<RequirementData> items) {
        extractionLogic.complete(extractionId, mode, items);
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

    private ExtractionResponse toResponse(Extraction extraction) {
        return toResponses(List.of(extraction)).getFirst();
    }

    private List<ExtractionResponse> toResponses(List<Extraction> extractions) {
        var requirements = extractionLogic.requirementsOf(extractions.stream().map(Extraction::getId).toList());
        return extractions.stream()
                .map(e -> toResponse(e, requirements.getOrDefault(e.getId(), List.of())))
                .toList();
    }

    private static ExtractionResponse toResponse(Extraction e, List<Requirement> items) {
        var requirements = items.stream().map(RequirementService::toResponse).toList();
        var mode = e.getAiMode() == null ? null : e.getAiMode().name();
        return new ExtractionResponse(
                e.getId(), e.getTenderId(), e.getStatus().name(), mode, e.getFailureReason(), e.getCreatedAt(),
                requirements);
    }
}
