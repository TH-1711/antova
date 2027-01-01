package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.UUID;

/** valid là false khi thứ đã duyệt đã đổi, hoặc có lần duyệt mới hơn. */
public record ApprovalResponse(
        UUID id, UUID bidId, int gate, UUID draftId, UUID approvedBy, Instant approvedAt, boolean valid) {}
