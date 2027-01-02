package vn.antova.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DepartmentUpdateRequest(
        @NotBlank(message = "Nhập tên phòng.") @Size(max = 100, message = "Tên phòng tối đa 100 ký tự.") String name,
        @NotNull(message = "Chọn bật hoặc tắt.") Boolean active) {}
