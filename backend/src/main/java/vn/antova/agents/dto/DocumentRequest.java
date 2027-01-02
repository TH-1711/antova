package vn.antova.agents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** expiresOn trống nghĩa là không có ngày hết hiệu lực. */
public record DocumentRequest(
        @NotBlank(message = "Nhập tên tài liệu.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String title,
        @NotBlank(message = "Nhập nội dung.") @Size(max = 40000, message = "Nội dung tối đa 40000 ký tự.")
        String content,
        LocalDate expiresOn) {}
