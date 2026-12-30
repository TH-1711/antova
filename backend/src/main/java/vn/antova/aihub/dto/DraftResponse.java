package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DraftResponse(
        UUID id,
        UUID bidId,
        String kind,
        String status,
        String aiMode,
        String failureReason,
        String content,
        List<CitationData> citations,
        String review,
        String reviewNote,
        Instant createdAt) {}
