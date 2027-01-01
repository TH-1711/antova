package vn.antova.aihub.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Cổng 3 bắt buộc có draftId, cổng 2 và 4 thì bỏ trống. */
public record ApprovalRequest(
        @NotNull(message = "Thiếu hồ sơ cần duyệt.") UUID bidId,
        @Min(value = 2, message = "Chỉ duyệt được cổng 2, 3 hoặc 4.")
        @Max(value = 4, message = "Chỉ duyệt được cổng 2, 3 hoặc 4.")
        int gate,
        UUID draftId) {}
