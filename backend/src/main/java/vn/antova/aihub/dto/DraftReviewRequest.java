package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DraftReviewRequest(
        @NotNull(message = "Chọn duyệt hoặc trả lại.") Boolean approved,
        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự.") String note) {}
