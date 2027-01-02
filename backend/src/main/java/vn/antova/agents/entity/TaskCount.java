package vn.antova.agents.entity;

import java.util.UUID;

/** Số task của một gói, theo phòng nhận, phòng giao và trạng thái. */
public record TaskCount(
        UUID bidId, UUID departmentId, UUID assignerDepartmentId, TaskStatus status, long total) {}
