package vn.antova.aihub.dto;

import java.math.BigDecimal;

/** Yêu cầu do job nhận từ AI, kèm kết quả cổng chống bịa. Bốn ô ngưỡng trống khi không đọc được ngưỡng. */
public record RequirementData(
        String name, String condition, int page, String quote, String severity,
        String metric, String op, BigDecimal value, String unit,
        boolean guardPassed, String guardReason) {}
