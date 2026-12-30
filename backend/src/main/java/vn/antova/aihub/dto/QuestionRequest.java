package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QuestionRequest(
        @NotBlank(message = "Nhập câu hỏi.") @Size(max = 1000, message = "Câu hỏi tối đa 1000 ký tự.") String text) {}
