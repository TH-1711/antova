package vn.antova.aihub.dto;

import java.time.Instant;

/** pageCount là 0 và updatedAt trống khi công ty chưa nạp HSMT. */
public record DocumentResponse(int pageCount, Instant updatedAt) {}
