package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** changes trống khi lần trích đọc cả HSMT. step là QUEUED, READING, SAVING, DONE hoặc FAILED. aiMode trống khi chưa xong. failureReason trống khi không có lời giải thích cụ thể. */
public record ExtractionResponse(
        UUID id,
        UUID tenderId,
        String status,
        String aiMode,
        String failureReason,
        Instant createdAt,
        List<RequirementResponse> requirements,
        String step,
        int percent,
        List<DocumentChange> changes) {}
