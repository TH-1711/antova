package vn.antova.agents.service;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.agents.dto.ConsultationDraft;
import vn.antova.agents.dto.ConsultationRequest;
import vn.antova.agents.dto.ConsultationResponse;
import vn.antova.agents.entity.Consultation;
import vn.antova.agents.logic.ConsultationLogic;
import vn.antova.common.security.CurrentUser;

/** Lưu và đọc lịch sử hỏi phòng ban. */
@Service
@Transactional
public class ConsultationService {

    private final ConsultationLogic consultationLogic;
    private final JsonMapper json;

    public ConsultationService(ConsultationLogic consultationLogic, JsonMapper json) {
        this.consultationLogic = consultationLogic;
        this.json = json;
    }

    /**
     * answer null là không có căn cứ. Nguồn lạ hoặc không có nguồn nào thì cũng coi như không có căn cứ,
     * dù dịch vụ AI nói gì.
     */
    public ConsultationResponse record(CurrentUser current, ConsultationRequest request, ConsultationDraft draft,
            String answer, List<ConsultationResponse.Citation> citations, String aiMode) {
        var found = answer != null && !citations.isEmpty();
        var saved = consultationLogic.save(new Consultation(
                current.companyId(), current.userId(), request.departmentId(), request.bidId(),
                draft.input().question(), found ? answer : draft.noAnswer(), found,
                json.writeValueAsString(found ? citations : List.of()), aiMode));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ConsultationResponse> mine(CurrentUser current, UUID departmentId) {
        return consultationLogic.mine(current.companyId(), current.userId(), departmentId).stream()
                .map(this::toResponse)
                .toList();
    }

    private ConsultationResponse toResponse(Consultation c) {
        var citations = Arrays.asList(
                json.readValue(c.getCitationsJson(), ConsultationResponse.Citation[].class));
        return new ConsultationResponse(c.getId(), c.getDepartmentId(), c.getBidId(), c.getQuestion(),
                c.getAnswer(), c.isFound(), citations, c.getAiMode(), c.getCreatedAt());
    }
}
