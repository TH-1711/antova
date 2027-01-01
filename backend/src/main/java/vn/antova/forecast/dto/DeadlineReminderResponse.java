package vn.antova.forecast.dto;

import java.time.Instant;
import java.util.UUID;

/** Một gói công ty đang theo sắp đóng thầu. daysMark là mốc đã nhắc: 1, 3 hoặc 7 ngày. */
public record DeadlineReminderResponse(
        UUID bidId, UUID tenderId, String tenderName, Instant closingAt, int daysMark) {}
