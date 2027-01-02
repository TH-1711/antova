package vn.antova.riskradar.dto;

import java.util.UUID;
import vn.antova.aihub.dto.RequirementResponse;

/**
 * Gói mà người dùng nói là đã trượt. requirement là yêu cầu họ chọn, trống khi tự nhập hoặc thua giá. scoredAs là kết
 * quả chấm đã lưu của yêu cầu đó, trống khi chưa chấm.
 */
public record LostBid(UUID id, boolean lost, RequirementResponse requirement, String scoredAs) {}
