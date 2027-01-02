package vn.antova.agents.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TaskPlanRequest(@NotNull(message = "Chọn gói thầu.") UUID bidId) {}
