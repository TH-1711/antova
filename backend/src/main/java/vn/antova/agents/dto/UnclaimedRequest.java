package vn.antova.agents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Giao yêu cầu của phòng vắng mặt cho một phòng trong đội. */
public record UnclaimedRequest(
        @NotBlank(message = "Thiếu phòng vắng mặt.") String departmentCode,
        @NotNull(message = "Chọn phòng nhận.") UUID departmentId) {}
