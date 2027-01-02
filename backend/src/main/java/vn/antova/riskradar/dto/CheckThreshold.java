package vn.antova.riskradar.dto;

import java.math.BigDecimal;

/** Một phép so gửi cho core chấm, khớp ScoreRequirement của ai-service. id chỉ dùng để đối chiếu kết quả. */
public record CheckThreshold(
        String id, String metric, String op, BigDecimal value, String unit, int page, String severity) {}
