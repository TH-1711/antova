package vn.antova.agents.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** expired do máy chủ tính theo ngày Việt Nam. canManage là được duyệt, ngừng dùng và bật chia sẻ. */
public record DocumentResponse(
        UUID id,
        UUID departmentId,
        String title,
        int version,
        String content,
        String status,
        boolean shared,
        LocalDate expiresOn,
        boolean expired,
        String approvedByName,
        Instant createdAt,
        boolean canManage) {}
