package vn.antova.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank(message = "Nhập tên phòng.") @Size(max = 100, message = "Tên phòng tối đa 100 ký tự.") String name) {}
