package vn.antova.aihub.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** dossier_id là id của gói thầu: hồ sơ của một công ty cho một gói. */
public record ScoreRequest(
        @JsonProperty("dossier_id") @NotNull(message = "Thiếu mã hồ sơ.") UUID dossierId) {}
