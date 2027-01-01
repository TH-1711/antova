package vn.antova.aihub.dto;

import java.util.UUID;

/** Tiến độ lần trích mới nhất của một hồ sơ. Chưa trích lần nào thì status là NONE, ID và bước để trống. */
public record ExtractionProgressResponse(
        UUID extractionId, String status, String step, int percent, String failureReason) {

    public static ExtractionProgressResponse none() {
        return new ExtractionProgressResponse(null, "NONE", null, 0, null);
    }
}
