package vn.antova.agents.dto;

import java.util.UUID;

/** Cả hai trống là chưa chọn. none là không đưa vào hồ sơ. */
public record TaskItemRequest(UUID dossierItemId, boolean none) {}
