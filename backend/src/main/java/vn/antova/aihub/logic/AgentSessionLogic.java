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
import vn.antova.aihub.dto.AgentSessionPrepared;
import vn.antova.aihub.entity.AgentSession;
import vn.antova.aihub.entity.AgentSessionKind;
import vn.antova.aihub.repo.AgentSessionRepo;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.web.ApiException;

/** Quy tắc của phiên agent: mỗi gói mỗi loại một phiên mở, phiên của công ty khác coi như không có. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AgentSessionLogic {

    private static final String NOT_FOUND = "Không tìm thấy phiên làm việc này.";

    private final AgentSessionRepo repo;

    public AgentSessionLogic(AgentSessionRepo repo) {
        this.repo = repo;
    }

    public Optional<AgentSession> findOpen(UUID companyId, UUID bidId, AgentSessionKind kind) {
        return repo.findByCompanyIdAndBidIdAndKindAndOpenTrue(companyId, bidId, kind);
    }

    /** Hai request tới cùng lúc đều qua được findOpen, nên ràng buộc trong database mới là chốt chặn cuối. */
    public AgentSession open(UUID companyId, UUID bidId, AgentSessionKind kind, int skippedRequirements) {
        return open(new AgentSession(companyId, bidId, kind, skippedRequirements, Instant.now()));
    }

    private AgentSession open(AgentSession session) {
        try {
            return repo.saveAndFlush(session);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "ai_running",
                    "Gói này đang có một phiên làm việc với agent. Mở phiên đó để làm tiếp.");
        }
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là phiên có tồn tại. */
    public AgentSession get(UUID companyId, UUID id) {
        return repo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    }

    public List<AgentSession> list(UUID companyId, UUID bidId, AgentSessionKind kind) {
        return repo.findTop20ByCompanyIdAndBidIdAndKindOrderByCreatedAtDescIdDesc(companyId, bidId, kind);
    }

    /** Gói của phiên, đọc mà không nạp phiên. */
    public UUID bidIdOf(UUID companyId, UUID id) {
        return repo.findBidId(id, companyId).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    }

    /**
     * Hai người mở cùng lúc dùng chung một phiên. Người này bị từ chối thì phiên đã bị bỏ, trong khi lượt của người
     * kia vẫn được nhận, nên phải ghi lại phiên: thiếu nó thì không ai đọc được lượt đang chạy.
     */
    public void started(UUID companyId, UUID bidId, AgentSessionPrepared prepared, AiMode mode) {
        repo.findByIdAndCompanyId(prepared.sessionId(), companyId)
                .orElseGet(() -> open(new AgentSession(prepared.sessionId(), companyId, bidId, prepared.kind(),
                        prepared.skippedRequirements(), Instant.now())))
                .started(mode);
    }

    /** ai-service chưa nhận lượt chạy thì phiên chưa từng có, bỏ đi để người dùng mở lại được. */
    public void discard(UUID companyId, UUID id) {
        repo.findByIdAndCompanyId(id, companyId).filter(session -> !session.isStarted()).ifPresent(repo::delete);
    }
}
