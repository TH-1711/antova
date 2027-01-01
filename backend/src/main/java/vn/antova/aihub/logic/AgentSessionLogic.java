package vn.antova.aihub.logic;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.AgentSession;
import vn.antova.aihub.entity.AgentSessionKind;
import vn.antova.aihub.repo.AgentSessionRepo;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.web.ApiException;

/** Quy tắc của phiên agent: mỗi gói mỗi loại một phiên mở, phiên của công ty khác coi như không có. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AgentSessionLogic {

    private final AgentSessionRepo repo;

    public AgentSessionLogic(AgentSessionRepo repo) {
        this.repo = repo;
    }

    public Optional<AgentSession> findOpen(UUID companyId, UUID bidId, AgentSessionKind kind) {
        return repo.findByCompanyIdAndBidIdAndKindAndOpenTrue(companyId, bidId, kind);
    }

    /** Hai request tới cùng lúc đều qua được findOpen, nên ràng buộc trong database mới là chốt chặn cuối. */
    public AgentSession open(UUID companyId, UUID bidId, AgentSessionKind kind, int skippedRequirements) {
        try {
            return repo.saveAndFlush(new AgentSession(companyId, bidId, kind, skippedRequirements, Instant.now()));
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "ai_running",
                    "Gói này đang có một phiên làm việc với agent. Mở phiên đó để làm tiếp.");
        }
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là phiên có tồn tại. */
    public AgentSession get(UUID companyId, UUID id) {
        return repo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy phiên làm việc này."));
    }

    public List<AgentSession> list(UUID companyId, UUID bidId, AgentSessionKind kind) {
        return repo.findTop20ByCompanyIdAndBidIdAndKindOrderByCreatedAtDescIdDesc(companyId, bidId, kind);
    }

    public void started(UUID companyId, UUID id, AiMode mode) {
        get(companyId, id).started(mode);
    }

    /** Phiên không còn việc gì cho agent hay người dùng thì nhường chỗ cho phiên mới. */
    public void close(UUID companyId, UUID id) {
        get(companyId, id).close();
    }

    /** ai-service chưa nhận lượt chạy thì phiên chưa từng có, bỏ đi để người dùng mở lại được. */
    public void discard(UUID companyId, UUID id) {
        repo.findByIdAndCompanyId(id, companyId).filter(session -> !session.isStarted()).ifPresent(repo::delete);
    }
}
