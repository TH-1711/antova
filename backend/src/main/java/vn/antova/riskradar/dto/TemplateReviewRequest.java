package vn.antova.riskradar.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TemplateReviewRequest(
        @NotNull(message = "Chọn duyệt hoặc không duyệt.") Boolean approved,
        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự.") String note) {}
