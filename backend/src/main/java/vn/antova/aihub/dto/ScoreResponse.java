package vn.antova.aihub.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Hợp đồng SCORE, giữ nguyên tên trường. */
public record ScoreResponse(
        @JsonProperty("dossier_id") String dossierId, List<Row> results, String conclusion) {

    public record Row(
            @JsonProperty("requirement_id") String requirementId, String status, String severity, String reason,
            int page, @JsonProperty("missing_docs") List<String> missingDocs) {}
}
