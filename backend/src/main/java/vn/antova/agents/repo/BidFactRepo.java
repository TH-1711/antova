package vn.antova.agents.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.BidFact;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface BidFactRepo extends BaseRepo<BidFact, UUID> {

    List<BidFact> findByCompanyIdAndBidId(UUID companyId, UUID bidId);

    /** Dòng đầu bảng của mọi gói. */
    List<BidFact> findByCompanyIdAndKindIsNull(UUID companyId);
}
