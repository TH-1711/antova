package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;

/** Sự kiện service phát ra; job nhận sau khi transaction đã commit. */
public record ScoreTurnRequested(
        UUID turnId, ScoreInput score, List<Detail> details, List<Exchange> history, String message) {

    /** Chữ của một yêu cầu đã xác nhận, cùng id với ngưỡng trong score. */
    public record Detail(UUID id, String name, String condition, int page, String quote) {}

    /** Một lượt đã xong. */
    public record Exchange(String message, String reply) {}
}
