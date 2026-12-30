package vn.antova.riskradar.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiskScanResponse(
        UUID id,
        UUID bidId,
        String status,
        String aiMode,
        String failureReason,
        List<WarningResponse> warnings,
        Instant createdAt) {}
