package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Một câu trả lời cho mọi câu hỏi của một việc cần bổ sung, như khi trả lời trong phiên. */
public record InfoAnswerRequest(
        @NotBlank(message = "Nhập câu trả lời.") @Size(max = 2000, message = "Nội dung tối đa 2000 ký tự.")
        String text) {}
