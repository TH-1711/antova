package vn.antova.aihub.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * dossier_id là id của gói thầu: hồ sơ của một công ty cho một gói. preliminary là chấm sơ bộ: gồm cả câu
 * qua cổng nhưng chưa xác nhận, và không lưu. Thiếu thì coi là chấm thật.
 */
public record ScoreRequest(
        @JsonProperty("dossier_id") @NotNull(message = "Thiếu mã hồ sơ.") UUID dossierId, Boolean preliminary) {

    public boolean isPreliminary() {
        return Boolean.TRUE.equals(preliminary);
    }
}
