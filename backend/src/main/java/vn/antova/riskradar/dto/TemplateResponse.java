package vn.antova.riskradar.dto;

import java.time.Instant;
import java.util.UUID;

/** lossCaseId trống khi ca gốc đã bị xóa; lossCaseTitle là tên chụp lúc soạn. */
public record TemplateResponse(
        UUID id,
        UUID lossCaseId,
        String lossCaseTitle,
        String category,
        String title,
        String metric,
        String requirementGroup,
        String op,
        String status,
        String note,
        Instant createdAt,
        Instant decidedAt) {}
