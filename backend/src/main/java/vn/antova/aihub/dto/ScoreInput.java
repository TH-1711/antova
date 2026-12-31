package vn.antova.aihub.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Đầu vào chấm đã lọc theo công ty: chỉ yêu cầu và chỉ số đã xác nhận. Khớp với ScoreRequest của ai-service. */
public record ScoreInput(UUID dossierId, List<Threshold> requirements, List<Fact> facts) {

    public record Threshold(
            UUID id, String metric, String op, BigDecimal value, String unit, int page, String severity) {}

    public record Fact(String field, BigDecimal value, String unit, LocalDate expiresOn, List<String> missingDocs) {}
}
