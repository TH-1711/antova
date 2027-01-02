package vn.antova.riskradar.service;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.LossCasesNeeded;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.service.DossierService;
import vn.antova.aihub.service.ExtractionService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.dto.TenderResponse;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.TenderService;
import vn.antova.riskradar.dto.LossCaseCount;
import vn.antova.riskradar.dto.LossCaseRequest;
import vn.antova.riskradar.dto.LossCaseResponse;
import vn.antova.riskradar.dto.LossMatch;
import vn.antova.riskradar.dto.LossMatchResponse;
import vn.antova.riskradar.dto.LostBid;
import vn.antova.riskradar.dto.MatchedBy;
import vn.antova.riskradar.dto.RelevantCase;
import vn.antova.riskradar.entity.LossCase;
import vn.antova.riskradar.logic.LossCaseLogic;

@Service
@Transactional
public class LossCaseService {

    private static final String LOST = "LOST";

    private final LossCaseLogic lossCaseLogic;
    private final BidService bidService;
    private final TenderService tenderService;
    private final ExtractionService extractionService;
    private final DossierService dossierService;
    private final FieldPackService fieldPackService;

    public LossCaseService(
            LossCaseLogic lossCaseLogic, BidService bidService, TenderService tenderService,
            ExtractionService extractionService, DossierService dossierService, FieldPackService fieldPackService) {
        this.lossCaseLogic = lossCaseLogic;
        this.bidService = bidService;
        this.tenderService = tenderService;
        this.extractionService = extractionService;
        this.dossierService = dossierService;
        this.fieldPackService = fieldPackService;
    }

    @Transactional(readOnly = true)
    public Page<LossCaseResponse> list(CurrentUser user, UUID bidId, int page, int perPage) {
        var cases = bidId == null
                ? lossCaseLogic.list(user.companyId(), page, perPage)
                : lossCaseLogic.listByBid(user.companyId(), bidId, page, perPage);
        return cases.map(LossCaseService::toResponse);
    }

    @Transactional(readOnly = true)
    public List<RelevantCase> related(
            CurrentUser user, TenderResponse tender, List<RequirementResponse> requirements) {
        return earlierMatches(user, tender, requirements).stream()
                .map(m -> toRelevant(m.lossCase(), m.by().name(), m.requirementIds()))
                .toList();
    }

    /** Ca cũ cùng chỉ số hoặc cùng nhóm với yêu cầu của gói, để xem trước khi quyết định dự thầu. */
    @Transactional(readOnly = true)
    public List<LossMatchResponse> matches(CurrentUser user, UUID tenderId) {
        var requirements = extractionService.latestRequirements(user, tenderId);
        return earlierMatches(user, tenderService.get(tenderId), requirements).stream()
                .filter(match -> match.by() != MatchedBy.TEXT)
                .map(match -> new LossMatchResponse(
                        toResponse(match.lossCase()), match.by().name(), match.requirementIds()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LossCaseCount> counts(CurrentUser user) {
        return lossCaseLogic.countByCategory(user.companyId());
    }

    /**
     * TovaBot và đội agent học từ cùng những ca mà lần quét rủi ro nhìn thấy, kèm điểm kiểm đã duyệt của bản gói mới
     * nhất.
     */
    @EventListener
    @Transactional(readOnly = true)
    public void supply(LossCasesNeeded request) {
        var found = request.everyCase()
                ? everyCase(request.user(), request.tender())
                : related(request.user(), request.tender(), request.requirements());
        var cases = fieldPackService.annotate(request.user().companyId(), found);
        request.provide(cases, cases.stream().map(c -> c.id().toString()).toList());
    }

    private List<RelevantCase> everyCase(CurrentUser user, TenderResponse tender) {
        return lossCaseLogic.everyCase(user.companyId(), tender.category(), bidService.lostBids(user).keySet()).stream()
                .map(c -> toRelevant(c, null, List.of()))
                .toList();
    }

    /** Không tính ca ghi cho chính gói này, vì đó không phải lần trước: gói đã trượt không tự cảnh báo về mình. */
    private List<LossMatch> earlierMatches(
            CurrentUser user, TenderResponse tender, List<RequirementResponse> requirements) {
        var earlier = new HashMap<>(bidService.lostBids(user));
        earlier.values().removeIf(tender.id()::equals);
        return lossCaseLogic.match(user.companyId(), tender.category(), requirements, earlier.keySet());
    }

    public LossCaseResponse create(CurrentUser user, LossCaseRequest request) {
        var bid = request.bidId() == null ? null : lostBid(user, request);
        return toResponse(lossCaseLogic.create(user.companyId(), request, bid));
    }

    /** Yêu cầu và kết quả chấm đọc từ dữ liệu của gói, không nhận từ request. */
    private LostBid lostBid(CurrentUser user, LossCaseRequest request) {
        var tenderId = bidService.get(user, request.bidId()).tender().id();
        // Khóa tới hết transaction, để hai lần lưu cùng lúc không thành hai ca.
        var bid = bidService.lockByTender(user, tenderId).orElseThrow();
        var lost = LOST.equals(bid.status());
        if (request.requirementId() == null) {
            return new LostBid(bid.id(), lost, null, null);
        }
        var requirement = extractionService.latestRequirements(user, tenderId).stream()
                .filter(r -> r.id().equals(request.requirementId()))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound(
                        "Không tìm thấy yêu cầu này trong gói thầu. Tải lại trang rồi chọn lại."));
        return new LostBid(bid.id(), lost, requirement, dossierService.scoredAs(user, bid.id(), requirement.id()));
    }

    public void delete(CurrentUser user, UUID id) {
        lossCaseLogic.delete(user.companyId(), id);
    }

    private static LossCaseResponse toResponse(LossCase c) {
        var r = c.getRequirement();
        var s = c.getSource();
        return new LossCaseResponse(
                c.getId(), c.getTitle(), c.getCategory(), c.getReason(), c.getLesson(), c.isShared(),
                c.getBidId(), c.getCause() == null ? null : c.getCause().name(), c.isMissedClarification(),
                r == null ? null : new LossCaseResponse.Requirement(
                        r.name(), r.condition(), r.group(), r.page(), r.quote(), r.scoredAs()),
                s == null ? null : new LossCaseResponse.Source(s.document(), s.page(), s.quote()));
    }

    private static RelevantCase toRelevant(LossCase c, String matchedBy, List<UUID> requirementIds) {
        return new RelevantCase(
                c.getId(), c.getTitle(), c.getCategory(), c.getReason(), c.getLesson(),
                c.getCause() == null ? null : c.getCause().name(), matchedBy, requirementIds, c.getSource() != null);
    }
}
