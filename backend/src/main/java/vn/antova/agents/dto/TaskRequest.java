package vn.antova.agents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record TaskRequest(
        @NotNull(message = "Chọn gói thầu.") UUID bidId,
        @NotNull(message = "Chọn phòng nhận.") UUID departmentId,
        UUID parentId,
        @NotBlank(message = "Nhập tên task.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String title,
        @NotBlank(message = "Mô tả việc cần làm.") @Size(max = 4000, message = "Mô tả tối đa 4000 ký tự.")
        String detail,
        @Pattern(regexp = "A0[2-9]", message = "Action không có trong danh mục.") String actionCode,
        Instant deadline) {}
