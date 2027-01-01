package vn.antova.aihub.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;

/**
 * Kết quả một lần trích. kept là yêu cầu giữ lại từ lần trước, kèm số trang mới. changes trống khi đọc cả
 * HSMT.
 */
public record ExtractionOutcome(
        AiMode mode, List<RequirementData> items, Map<UUID, Integer> kept, List<DocumentChange> changes) {

    public static ExtractionOutcome full(AiMode mode, List<RequirementData> items) {
        return new ExtractionOutcome(mode, items, Map.of(), null);
    }
}
