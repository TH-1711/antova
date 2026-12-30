package vn.antova.riskradar.dto;

import java.util.UUID;

/** shared là ca dùng chung, công ty không xóa được. */
public record LossCaseResponse(
        UUID id, String title, String category, String reason, String lesson, boolean shared) {}
