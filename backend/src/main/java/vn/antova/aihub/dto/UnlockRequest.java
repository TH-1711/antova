package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnlockRequest(
        @NotBlank(message = "Ghi lý do mở khóa.") @Size(max = 500, message = "Lý do tối đa 500 ký tự.")
        String reason) {}
