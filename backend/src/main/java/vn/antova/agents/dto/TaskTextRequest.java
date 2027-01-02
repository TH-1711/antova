package vn.antova.agents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Một đoạn chữ người dùng gửi: tin nhắn hoặc kết quả công việc. */
public record TaskTextRequest(
        @NotBlank(message = "Nhập nội dung.") @Size(max = 20000, message = "Tối đa 20000 ký tự.") String content) {}
