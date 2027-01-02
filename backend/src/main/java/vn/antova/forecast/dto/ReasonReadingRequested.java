package vn.antova.forecast.dto;

import java.util.UUID;

/** Sự kiện service phát ra khi NO GO có lý do; job nhận sau khi transaction đã commit. */
public record ReasonReadingRequested(UUID readingId, String reason, ReasonTender tender) {}
