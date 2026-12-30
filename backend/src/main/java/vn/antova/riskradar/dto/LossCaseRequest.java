package vn.antova.riskradar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LossCaseRequest(
        @NotBlank(message = "Nhập tên ca trượt.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String title,
        @NotBlank(message = "Chọn lĩnh vực.") @Size(max = 50, message = "Lĩnh vực tối đa 50 ký tự.") String category,
        @NotBlank(message = "Nhập lý do trượt.") @Size(max = 1000, message = "Lý do tối đa 1000 ký tự.") String reason,
        @NotBlank(message = "Nhập bài học rút ra.") @Size(max = 1000, message = "Bài học tối đa 1000 ký tự.")
                String lesson) {}
