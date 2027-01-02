package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.antova.company.dto.CapabilityResponse;
import vn.antova.forecast.dto.TenderResponse;

/**
 * Lệnh mở một lượt agent gửi sang ai-service, khớp StartRun trong ai-service/app/model/run.py.
 * score là đầu vào chấm của cả gói, đúng như gửi cho /v1/score, để agent đọc kết quả chấm của phần mình.
 * lossCases là các ca trượt công ty được thấy, để bước soi chỉ ra bản nháp đang lặp lại lý do trượt nào.
 */
public record AgentRunStart(
        UUID runId, UUID companyId, UUID bidId, Instant closingAt, List<String> agents, TenderResponse tender,
        List<Requirement> requirements, List<CapabilityResponse> facts, ScoreInput score,
        List<Object> lossCases) {

    /** group quyết định agent nào nhận yêu cầu này. id nối yêu cầu với dòng của nó trong đầu vào chấm. */
    public record Requirement(UUID id, String group, String name, String condition, int page, String quote) {}
}
