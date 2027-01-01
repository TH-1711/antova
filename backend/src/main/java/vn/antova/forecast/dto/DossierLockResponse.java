package vn.antova.forecast.dto;

import java.time.Instant;
import java.util.UUID;

/** Ba trường mở khóa là null khi đang khóa. */
public record DossierLockResponse(
        UUID id,
        UUID bidId,
        int version,
        UUID lockedBy,
        Instant lockedAt,
        String manifest,
        UUID unlockedBy,
        Instant unlockedAt,
        String unlockReason) {}
