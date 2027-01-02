package vn.antova.riskradar.service;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.service.CompanyService;
import vn.antova.riskradar.dto.TemplateContent;
import vn.antova.riskradar.dto.TemplateCreateRequest;
import vn.antova.riskradar.dto.TemplateResponse;
import vn.antova.riskradar.dto.TemplateReviewRequest;
import vn.antova.riskradar.entity.CheckTemplate;
import vn.antova.riskradar.logic.CheckTemplateLogic;
import vn.antova.riskradar.logic.LossCaseLogic;

@Service
@Transactional
public class TemplateService {

    private final CheckTemplateLogic templateLogic;
    private final LossCaseLogic lossCaseLogic;
    private final FieldPackService fieldPackService;
    private final CompanyService companyService;

    public TemplateService(
            CheckTemplateLogic templateLogic, LossCaseLogic lossCaseLogic, FieldPackService fieldPackService,
            CompanyService companyService) {
        this.templateLogic = templateLogic;
        this.lossCaseLogic = lossCaseLogic;
        this.fieldPackService = fieldPackService;
        this.companyService = companyService;
    }

    @Transactional(readOnly = true)
    public Page<TemplateResponse> list(CurrentUser user, String status, int page, int perPage) {
        return templateLogic.list(user.companyId(), status, page, perPage).map(TemplateService::toResponse);
    }

    public TemplateResponse create(CurrentUser user, TemplateCreateRequest request) {
        var source = lossCaseLogic.visible(user.companyId(), request.lossCaseId());
        return toResponse(templateLogic.create(user.companyId(), source, request.content()));
    }

    public TemplateResponse update(CurrentUser user, UUID id, TemplateContent content) {
        return toResponse(templateLogic.update(user.companyId(), id, content));
    }

    public TemplateResponse review(CurrentUser user, UUID id, TemplateReviewRequest request) {
        // Khóa trước mọi lần đọc: số phiên bản gói và danh sách mẫu đã duyệt phải thấy lượt duyệt liền trước.
        companyService.lock(user.companyId());
        var template = templateLogic.owned(user.companyId(), id);
        if (templateLogic.decide(template, request)) {
            fieldPackService.publish(user.companyId(), template.getCategory());
        }
        return toResponse(template);
    }

    private static TemplateResponse toResponse(CheckTemplate t) {
        return new TemplateResponse(
                t.getId(), t.getLossCaseId(), t.getLossCaseTitle(), t.getCategory(), t.getTitle(), t.getMetric(),
                t.getRequirementGroup(), t.getOp(), t.getStatus().name(), t.getNote(), t.getCreatedAt(),
                t.getDecidedAt());
    }
}
