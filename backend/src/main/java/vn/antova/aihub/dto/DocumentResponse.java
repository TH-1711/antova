package vn.antova.aihub.dto;

import java.time.Instant;

/**
 * pageCount là 0 và updatedAt trống khi công ty chưa nạp HSMT. indexStatus là PENDING, DONE hoặc FAILED;
 * trống với bản nạp từ trước khi có chỉ mục. Hai số đếm chỉ có khi DONE,
 * indexFailureReason chỉ có khi FAILED.
 */
public record DocumentResponse(
        int pageCount,
        Instant updatedAt,
        String indexStatus,
        Integer clauseCount,
        Integer linkCount,
        String indexFailureReason) {}
