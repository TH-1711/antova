package vn.antova.riskradar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Soạn mẫu từ một ca trượt. Lĩnh vực của mẫu lấy từ ca, không nhận từ request. */
public record TemplateCreateRequest(
        @NotNull(message = "Chọn ca trượt.") UUID lossCaseId,
        @NotBlank(message = "Nhập tên mẫu.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String title,
        String metric,
        String requirementGroup,
        String op) {

    public TemplateContent content() {
        return new TemplateContent(title, metric, requirementGroup, op);
    }
}
