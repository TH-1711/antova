package vn.antova.riskradar.logic;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.riskradar.dto.TemplateContent;
import vn.antova.riskradar.dto.TemplateReviewRequest;
import vn.antova.riskradar.entity.CheckTemplate;
import vn.antova.riskradar.entity.LossCase;
import vn.antova.riskradar.entity.TemplateStatus;
import vn.antova.riskradar.repo.CheckTemplateRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class CheckTemplateLogic {

    /** Năm chỉ số core chấm so được, khớp ai-service/app/rules/fields.yaml. */
    private static final Set<String> METRICS = Set.of(
            "avg_revenue", "net_worth", "similar_contract_value", "similar_contract_count", "key_personnel_count");
    private static final Set<String> GROUPS = Set.of(
            "hop_le", "bao_dam_du_thau", "tai_chinh", "kinh_nghiem", "nhan_su", "ky_thuat", "tien_do", "bao_hanh",
            "giay_to");
    private static final Set<String> OPERATORS = Set.of(">=", "<=");

    private final CheckTemplateRepo templateRepo;

    public CheckTemplateLogic(CheckTemplateRepo templateRepo) {
        this.templateRepo = templateRepo;
    }

    /** status trống là mọi trạng thái. Mẫu mới nhất đứng trước. */
    public Page<CheckTemplate> list(UUID companyId, String status, int page, int perPage) {
        var pageable = PageRequest.of(page - 1, perPage, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
        if (status == null || status.isBlank()) {
            return templateRepo.findByCompanyId(companyId, pageable);
        }
        return templateRepo.findByCompanyIdAndStatus(companyId, TemplateStatus.valueOf(status), pageable);
    }

    public CheckTemplate create(UUID companyId, LossCase source, TemplateContent content) {
        requireCondition(content);
        var template = new CheckTemplate(companyId, source, Instant.now());
        write(template, content);
        return templateRepo.save(template);
    }

    /** Mẫu đã duyệt đang nằm trong gói, phải bỏ duyệt rồi mới sửa được. */
    public CheckTemplate update(UUID companyId, UUID id, TemplateContent content) {
        var template = owned(companyId, id);
        requireCondition(content);
        if (template.isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "template_approved",
                    "Mẫu đã duyệt. Bỏ duyệt rồi mới sửa được.");
        }
        write(template, content);
        return template;
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
    public CheckTemplate owned(UUID companyId, UUID id) {
        return templateRepo.findOwnedForUpdate(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy mẫu kiểm."));
    }

    /** Trả true khi tập mẫu đã duyệt đổi. Lượt duyệt lặp lại kết quả đang có thì giữ nguyên bản ghi. */
    public boolean decide(CheckTemplate template, TemplateReviewRequest request) {
        var decision = request.approved() ? TemplateStatus.APPROVED : TemplateStatus.REJECTED;
        if (template.getStatus() == decision) {
            return false;
        }
        var wasApproved = template.isApproved();
        var note = request.note() == null || request.note().isBlank() ? null : request.note().strip();
        template.decide(decision, note, Instant.now());
        return wasApproved || template.isApproved();
    }

    public List<CheckTemplate> approved(UUID companyId, String category) {
        return templateRepo.findByCompanyIdAndCategoryAndStatusOrderByDecidedAtAscIdAsc(
                companyId, category, TemplateStatus.APPROVED);
    }

    private static void write(CheckTemplate template, TemplateContent content) {
        template.write(content.title().strip(), content.metric(), content.requirementGroup(), content.op());
    }

    private static void requireCondition(TemplateContent content) {
        var valid = content.metric() != null ? isMetricCondition(content) : isGroupCondition(content);
        if (!valid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error",
                    "Chọn một chỉ số kèm phép so sánh, hoặc một nhóm yêu cầu.");
        }
    }

    private static boolean isMetricCondition(TemplateContent content) {
        return content.requirementGroup() == null && METRICS.contains(content.metric())
                && content.op() != null && OPERATORS.contains(content.op());
    }

    private static boolean isGroupCondition(TemplateContent content) {
        return content.requirementGroup() != null && GROUPS.contains(content.requirementGroup())
                && content.op() == null;
    }
}
