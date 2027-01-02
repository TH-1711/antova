package vn.antova.riskradar.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.LossCasesNeeded;
import vn.antova.common.security.CurrentUser;
import vn.antova.riskradar.dto.LossCaseCount;
import vn.antova.riskradar.dto.LossCaseRequest;
import vn.antova.riskradar.dto.LossCaseResponse;
import vn.antova.riskradar.entity.LossCase;
import vn.antova.riskradar.logic.LossCaseLogic;

@Service
@Transactional
public class LossCaseService {

    private final LossCaseLogic lossCaseLogic;
    private final FieldPackService fieldPackService;

    public LossCaseService(LossCaseLogic lossCaseLogic, FieldPackService fieldPackService) {
        this.lossCaseLogic = lossCaseLogic;
        this.fieldPackService = fieldPackService;
    }

    @Transactional(readOnly = true)
    public Page<LossCaseResponse> list(CurrentUser user, int page, int perPage) {
        return lossCaseLogic.list(user.companyId(), page, perPage).map(LossCaseService::toResponse);
    }

    @Transactional(readOnly = true)
    public List<LossCaseResponse> relevant(CurrentUser user, String category) {
        return lossCaseLogic.relevant(user.companyId(), category).stream().map(LossCaseService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<LossCaseCount> counts(CurrentUser user) {
        return lossCaseLogic.countByCategory(user.companyId());
    }

    /**
     * AI Hub học từ cùng những ca mà lần quét rủi ro nhìn thấy, kèm điểm kiểm đã duyệt của bản gói mới nhất.
     */
    @EventListener
    @Transactional(readOnly = true)
    public void supply(LossCasesNeeded request) {
        var found = relevant(request.user(), request.category());
        var cases = fieldPackService.annotate(request.user().companyId(), found);
        request.provide(cases, cases.stream().map(c -> c.id().toString()).toList());
    }

    public LossCaseResponse create(CurrentUser user, LossCaseRequest request) {
        return toResponse(lossCaseLogic.create(user.companyId(), request));
    }

    public void delete(CurrentUser user, UUID id) {
        lossCaseLogic.delete(user.companyId(), id);
    }

    private static LossCaseResponse toResponse(LossCase c) {
        return new LossCaseResponse(
                c.getId(), c.getTitle(), c.getCategory(), c.getReason(), c.getLesson(), c.isShared());
    }
}
