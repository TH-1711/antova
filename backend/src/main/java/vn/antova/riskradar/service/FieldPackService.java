package vn.antova.riskradar.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.riskradar.dto.FieldPackResponse;
import vn.antova.riskradar.dto.LossCaseResponse;
import vn.antova.riskradar.dto.PackCheck;
import vn.antova.riskradar.entity.FieldPackCheck;
import vn.antova.riskradar.entity.FieldPackVersion;
import vn.antova.riskradar.logic.CheckTemplateLogic;
import vn.antova.riskradar.logic.FieldPackLogic;

@Service
@Transactional
public class FieldPackService {

    private final FieldPackLogic packLogic;
    private final CheckTemplateLogic templateLogic;

    public FieldPackService(FieldPackLogic packLogic, CheckTemplateLogic templateLogic) {
        this.packLogic = packLogic;
        this.templateLogic = templateLogic;
    }

    /** Phiên bản mới là mọi mẫu đang được duyệt của công ty trong lĩnh vực. */
    public void publish(UUID companyId, String category) {
        var pack = packLogic.open(companyId, category);
        packLogic.fill(pack, templateLogic.approved(companyId, category));
    }

    /** number trống là bản mới nhất. */
    @Transactional(readOnly = true)
    public FieldPackResponse get(CurrentUser user, String category, Integer number) {
        if (number == null) {
            return latest(user.companyId(), category);
        }
        return packLogic.numbered(user.companyId(), category, number)
                .map(this::toResponse)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy phiên bản gói lĩnh vực."));
    }

    @Transactional(readOnly = true)
    public FieldPackResponse latest(UUID companyId, String category) {
        return packLogic.latest(companyId, category)
                .map(this::toResponse)
                .orElseGet(() -> new FieldPackResponse(category, 0, null, List.of()));
    }

    /** Các ca gửi cho AI, kèm điểm kiểm đã duyệt của bản mới nhất theo lĩnh vực từng ca. */
    @Transactional(readOnly = true)
    public List<LossCaseResponse> annotate(UUID companyId, List<LossCaseResponse> cases) {
        var categories = cases.stream().map(LossCaseResponse::category).distinct().toList();
        return packLogic.annotate(cases, latestOf(companyId, categories));
    }

    /** Bản mới nhất của từng lĩnh vực đã có bản, đọc hai câu truy vấn cho mọi lĩnh vực. */
    private List<FieldPackResponse> latestOf(UUID companyId, Collection<String> categories) {
        var packs = packLogic.latestOf(companyId, categories);
        var checks = packLogic.checksOf(packs.stream().map(FieldPackVersion::getId).toList()).stream()
                .collect(Collectors.groupingBy(FieldPackCheck::getFieldPackVersionId));
        return packs.stream()
                .map(p -> toResponse(p, checks.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    private FieldPackResponse toResponse(FieldPackVersion pack) {
        return toResponse(pack, packLogic.checksOf(List.of(pack.getId())));
    }

    private static FieldPackResponse toResponse(FieldPackVersion pack, List<FieldPackCheck> checks) {
        return new FieldPackResponse(
                pack.getCategory(), pack.getVersion(), pack.getPublishedAt(),
                checks.stream().map(FieldPackService::toCheck).toList());
    }

    private static PackCheck toCheck(FieldPackCheck c) {
        return new PackCheck(
                c.getTemplateId(), c.getTitle(), c.getMetric(), c.getRequirementGroup(), c.getOp(),
                c.getLossCaseId(), c.getLossCaseTitle());
    }
}
