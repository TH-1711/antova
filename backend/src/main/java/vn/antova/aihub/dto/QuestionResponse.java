package vn.antova.aihub.dto;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** citations rỗng nghĩa là TovaBot không tìm thấy căn cứ trong hồ sơ. */
public record QuestionResponse(
        UUID id,
        UUID bidId,
        String text,
        String status,
        String aiMode,
        String failureReason,
        String answer,
        List<CitationData> citations,
        Instant createdAt,
        @JsonRawValue String explanation) {}
