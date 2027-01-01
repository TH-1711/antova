package vn.antova.agents.dto;

import java.util.UUID;

/** Task vừa được người giao duyệt gửi. */
public record TaskDispatched(UUID companyId, UUID taskId, UUID departmentId, String title) {}
