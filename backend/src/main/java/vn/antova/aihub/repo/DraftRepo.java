package vn.antova.aihub.repo;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftKind;
import vn.antova.common.persistence.BidRunRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface DraftRepo extends BidRunRepo<Draft> {

    boolean existsByAgentSessionIdAndKind(UUID agentSessionId, DraftKind kind);
}
