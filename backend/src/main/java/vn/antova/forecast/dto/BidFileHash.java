package vn.antova.forecast.dto;

import java.util.UUID;

/** sha256 là null với file tải lên từ trước khi lưu mã băm. */
public record BidFileHash(UUID id, String fileName, String sha256) {}
