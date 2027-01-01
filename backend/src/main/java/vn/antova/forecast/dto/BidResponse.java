package vn.antova.forecast.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * nextStatuses là các trạng thái được phép chuyển tới, để frontend không chép lại quy tắc.
 * lockReason là LOCKED khi đang có bản khóa hồ sơ, SUBMITTED khi khóa do trạng thái, null khi không khóa.
 */
public record BidResponse(
        UUID id, TenderResponse tender, String status, List<String> nextStatuses, boolean dossierLocked,
        String lockReason,
        Instant updatedAt) {}
