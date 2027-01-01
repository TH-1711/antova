package vn.antova.forecast.dto;

import java.time.Instant;
import java.util.UUID;

/** meaning là điều hệ thống hiểu, viết cho người dùng đọc. quote là phần câu gốc nói lên điều đó. */
public record PreferenceSignalResponse(
        UUID id, String meaning, String quote, UUID tenderId, String tenderName, String aiMode, Instant createdAt) {}
