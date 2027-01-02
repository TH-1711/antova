package vn.antova.agents.entity;

import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.UUID;

/** Nội dung được giao. assignerDepartmentId trống là Bid Manager giao, parentId trống là task gốc. */
@Embeddable
public record TaskBrief(
        UUID bidId,
        UUID departmentId,
        UUID assignerDepartmentId,
        UUID parentId,
        String title,
        String detail,
        String actionCode,
        Instant deadline) {}
