package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Thêm mục, hoặc sửa tên, phòng soạn, bắt buộc. Sửa một mục đã bỏ thì mục trở lại. */
public record DossierItemRequest(
        @NotBlank(message = "Nhập tên mục.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String name,
        @Pattern(regexp = "TEXT|FILE|MIXED|PRICE", message = "Kiểu mục không đúng.") String kind,
        @Size(max = 40) String departmentCode,
        boolean required) {}
