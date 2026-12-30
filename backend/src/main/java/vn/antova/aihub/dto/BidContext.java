package vn.antova.aihub.dto;

import java.util.List;
import vn.antova.company.dto.CapabilityResponse;
import vn.antova.forecast.dto.TenderResponse;

/** Những gì đã biết về một gói đang dự thầu, gửi kèm mọi lệnh AI. Khớp với BidContext trong ai-service. */
public record BidContext(
        TenderResponse tender, List<RequirementResponse> requirements, List<CapabilityResponse> capabilities) {}
