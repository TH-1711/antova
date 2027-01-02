package vn.antova.aihub.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Yêu cầu đã xác nhận của lần trích mới nhất kèm căn cứ, số yêu cầu chưa xác nhận, và chỉ số năng lực đã
 * xác nhận. Đầu vào của mẫu kiểm.
 */
public record ConfirmedInput(List<Item> requirements, int unconfirmed, List<ScoreInput.Fact> facts) {

    /** op, value và unit trống khi người dùng đã sửa điều kiện, vì ngưỡng AI đọc không còn đúng. */
    public record Item(
            UUID id, String name, int page, String quote, String severity, String metric, String group,
            String op, BigDecimal value, String unit) {}
}
