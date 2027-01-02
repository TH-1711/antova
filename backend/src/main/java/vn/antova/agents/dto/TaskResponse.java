package vn.antova.agents.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** messages rỗng ở danh sách, chỉ có khi xem một task. */
public record TaskResponse(
        UUID id,
        UUID bidId,
        UUID departmentId,
        UUID assignerDepartmentId,
        UUID parentId,
        String title,
        String detail,
        String actionCode,
        Instant deadline,
        String status,
        String result,
        JsonNode workPackage,
        String aiMode,
        String failureReason,
        Instant createdAt,
        Instant updatedAt,
        Instant sentAt,
        boolean canApprove,
        boolean canWork,
        boolean outdated,
        UUID dossierItemId,
        boolean noDossier,
        List<Message> messages) {

    public record Message(
            UUID id, String authorName, String kind, String body, UUID fileId, Instant createdAt) {}
}
