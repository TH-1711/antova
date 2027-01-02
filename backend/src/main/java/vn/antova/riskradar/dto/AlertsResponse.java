package vn.antova.riskradar.dto;

import java.util.List;
import java.util.UUID;

/**
 * checked là số điểm kiểm có ít nhất một yêu cầu khớp. emptyReason là no_checks, no_confirmed_requirements
 * hoặc null.
 */
public record AlertsResponse(
        UUID bidId,
        String category,
        int packVersion,
        int checked,
        int unconfirmed,
        String emptyReason,
        List<Alert> alerts) {

    /** Một cảnh báo cho mỗi điểm kiểm. status là khong_dat hoặc chua_ro. */
    public record Alert(
            UUID templateId,
            String title,
            String metric,
            String requirementGroup,
            String op,
            String status,
            UUID lossCaseId,
            String lossCaseTitle,
            List<Finding> requirements) {}

    /** Một yêu cầu không đạt, kèm số trang và câu trích. id là ID của yêu cầu. */
    public record Finding(
            UUID id, String name, int page, String quote, String status, String severity, String reason) {}
}
