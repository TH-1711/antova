package vn.antova.riskradar.dto;

import java.util.UUID;

/** Một điểm kiểm trong gói lĩnh vực: ảnh chụp mẫu lúc phát hành. */
public record PackCheck(
        UUID templateId,
        String title,
        String metric,
        String requirementGroup,
        String op,
        UUID lossCaseId,
        String lossCaseTitle) {}
