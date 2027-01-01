package vn.antova.forecast.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Một kế hoạch được báo sớm. Cờ sample bật nghĩa là dữ liệu mẫu. */
public record EarlyAlertResponse(
        UUID id,
        String planCode,
        String name,
        String investor,
        String category,
        String province,
        BigDecimal estimatedPrice,
        LocalDate expectedMonth,
        String sourceUrl,
        boolean sample,
        List<Preparation> preparations) {

    public record Preparation(String task, boolean sample) {}
}
