package vn.antova.aihub.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;

/** Kết quả đã lưu: các trường như hợp đồng SCORE, thêm lúc chấm. */
public record SavedScoreResponse(
        @JsonProperty("dossier_id") String dossierId, List<ScoreResponse.Row> results, String conclusion,
        Instant scoredAt,
        // true: yêu cầu đã được trích lại sau lúc chấm, nên kết quả này có thể không còn đúng.
        boolean stale) {}
