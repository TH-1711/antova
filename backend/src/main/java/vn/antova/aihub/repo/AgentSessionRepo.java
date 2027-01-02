package vn.antova.aihub.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.AgentSession;
import vn.antova.aihub.entity.AgentSessionKind;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface AgentSessionRepo extends BaseRepo<AgentSession, UUID> {

    Optional<AgentSession> findByIdAndCompanyId(UUID id, UUID companyId);

    /** Không nạp phiên, để sau khi khóa gói còn đọc được bản mới nhất. */
    @Query("select s.bidId from AgentSession s where s.id = :id and s.companyId = :companyId")
    Optional<UUID> findBidId(UUID id, UUID companyId);

    Optional<AgentSession> findByCompanyIdAndBidIdAndKindAndOpenTrue(UUID companyId, UUID bidId, AgentSessionKind kind);

    List<AgentSession> findTop20ByCompanyIdAndBidIdAndKindOrderByCreatedAtDescIdDesc(
            UUID companyId, UUID bidId, AgentSessionKind kind);
}
