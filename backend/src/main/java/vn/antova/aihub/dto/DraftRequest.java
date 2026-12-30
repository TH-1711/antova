package vn.antova.aihub.dto;

import jakarta.validation.constraints.NotBlank;

public record DraftRequest(@NotBlank(message = "Chọn mục cần soạn.") String kind) {}
