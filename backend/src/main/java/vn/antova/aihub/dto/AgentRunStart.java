package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.antova.company.dto.CapabilityResponse;
import vn.antova.forecast.dto.TenderResponse;

/** Lệnh mở một lượt agent gửi sang ai-service, khớp StartRun trong ai-service/app/model/run.py. */
public record AgentRunStart(
        UUID runId, UUID companyId, UUID bidId, Instant closingAt, List<String> agents, TenderResponse tender,
        List<Requirement> requirements, List<CapabilityResponse> facts) {

    /** group quyết định agent nào nhận yêu cầu này. */
    public record Requirement(String group, String name, String condition, int page, String quote) {}
}
