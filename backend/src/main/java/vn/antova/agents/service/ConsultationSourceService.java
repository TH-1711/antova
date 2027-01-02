package vn.antova.agents.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.dto.AgentResponse;
import vn.antova.agents.dto.ConsultationDraft;
import vn.antova.agents.dto.ConsultationInput;
import vn.antova.agents.dto.ConsultationRequest;
import vn.antova.agents.logic.KnowledgeLogic;
import vn.antova.aihub.service.BidContextService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;

/** Chọn những gì agent của phòng được dùng để trả lời người hỏi. Lọc ở đây, trước khi tới mô hình. */
@Service
@Transactional(readOnly = true)
public class ConsultationSourceService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AgentService agentService;
    private final KnowledgeLogic knowledgeLogic;
    private final BidContextService bidContextService;

    public ConsultationSourceService(
            AgentService agentService, KnowledgeLogic knowledgeLogic, BidContextService bidContextService) {
        this.agentService = agentService;
        this.knowledgeLogic = knowledgeLogic;
        this.bidContextService = bidContextService;
    }

    public ConsultationDraft prepare(CurrentUser current, ConsultationRequest request) {
        var agent = agent(current, request.departmentId());
        var documents = new ArrayList<ConsultationInput.Document>();
        var sources = new LinkedHashMap<String, ConsultationDraft.Source>();
        if (agent.dataScopes().contains("KNOWLEDGE")) {
            var today = LocalDate.now(ZONE);
            for (var d : knowledgeLogic.usable(current.companyId(), request.departmentId(), today)) {
                var id = d.getId().toString();
                documents.add(new ConsultationInput.Document(id, d.getTitle(), d.getContent()));
                sources.put(id, new ConsultationDraft.Source(d.getTitle(), d.getVersion(), d.getExpiresOn()));
            }
        }
        if (request.bidId() != null && agent.dataScopes().contains("TENDER_DOCUMENT")) {
            addRequirements(current, request.bidId(), documents, sources);
        }
        var input = new ConsultationInput(agent.departmentName(), request.question().strip(), documents);
        return new ConsultationDraft(input, sources, noAnswer(agent));
    }

    private AgentResponse agent(CurrentUser current, UUID departmentId) {
        var agent = agentService.list(current).stream()
                .filter(a -> a.departmentId().equals(departmentId))
                .findFirst().orElseThrow(() -> ApiException.notFound("Không tìm thấy phòng."));
        if (!agent.enabled() || !agent.departmentActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "agent_disabled", "Agent của phòng này đang tắt.");
        }
        return agent;
    }

    private void addRequirements(CurrentUser current, UUID bidId,
            ArrayList<ConsultationInput.Document> documents, Map<String, ConsultationDraft.Source> sources) {
        var requirements = bidContextService.get(current, bidId).requirements();
        for (var i = 0; i < Math.min(requirements.size(), 40); i++) {
            var r = requirements.get(i);
            var id = "hsmt-" + i;
            var title = "HSMT trang " + r.page();
            documents.add(new ConsultationInput.Document(id, title, r.name() + ": " + r.condition() + "\n" + r.quote()));
            sources.put(id, new ConsultationDraft.Source(title, null, null));
        }
    }

    private static String noAnswer(AgentResponse agent) {
        var person = agent.ownerName() == null ? "trưởng phòng" : agent.ownerName();
        return "Chưa có căn cứ để trả lời trong tài liệu phòng %s chia sẻ. Hỏi trực tiếp %s."
                .formatted(agent.departmentName(), person);
    }
}
