package vn.antova.riskradar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nội dung sửa được của một mẫu. Dùng đúng một trong hai: metric kèm op, hoặc requirementGroup. */
public record TemplateContent(
        @NotBlank(message = "Nhập tên mẫu.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String title,
        String metric,
        String requirementGroup,
        String op) {}
