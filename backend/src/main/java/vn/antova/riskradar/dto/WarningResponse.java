package vn.antova.riskradar.dto;

import java.util.UUID;

public record WarningResponse(
        UUID id, String title, String detail, String severity, String lossCaseTitle, int page, String quote) {}
