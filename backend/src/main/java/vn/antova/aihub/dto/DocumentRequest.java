package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Các trang cách nhau bằng ký tự ngắt trang (form feed). */
public record DocumentRequest(
        @NotBlank(message = "Nhập nội dung HSMT.")
                @Size(max = 400_000, message = "HSMT tối đa 400.000 ký tự. Chỉ nạp các chương cần dùng.")
                String content) {}
