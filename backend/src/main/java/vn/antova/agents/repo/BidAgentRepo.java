package vn.antova.agents.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.BidAgent;
import vn.antova.agents.entity.BidOwner;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface BidAgentRepo extends BaseRepo<BidAgent, UUID> {
    List<BidAgent> findByCompanyIdAndBidId(UUID companyId, UUID bidId);

    @Query("""
            select new vn.antova.agents.entity.BidOwner(a.bidId, a.departmentId, a.profile.ownerUserId, a.inTeam)
            from BidAgent a where a.companyId = :companyId
            """)
    List<BidOwner> findOwners(UUID companyId);
}
