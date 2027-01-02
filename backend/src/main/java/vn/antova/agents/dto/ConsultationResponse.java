package vn.antova.agents.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tên, phiên bản và hạn của nguồn do máy chủ tra, không lấy từ mô hình. version null là trích từ HSMT. */
public record ConsultationResponse(
        UUID id,
        UUID departmentId,
        UUID bidId,
        String question,
        String answer,
        boolean found,
        List<Citation> citations,
        String aiMode,
        Instant createdAt) {
    public record Citation(String title, Integer version, LocalDate expiresOn, String quote) {}
}
