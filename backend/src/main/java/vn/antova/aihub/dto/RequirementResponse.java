package vn.antova.aihub.dto;

import java.util.UUID;

/** group và metric do bước trích gán, trống với HSMT trích trước khi có hai cột này. */
public record RequirementResponse(
        UUID id,
        String name,
        String condition,
        int page,
        String quote,
        String severity,
        boolean confirmed,
        boolean edited,
        String originalName,
        String originalCondition,
        String group,
        String metric,
        boolean guardPassed,
        String guardReason) {}
