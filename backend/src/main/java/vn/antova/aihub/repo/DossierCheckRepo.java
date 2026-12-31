package vn.antova.aihub.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.DossierCheck;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface DossierCheckRepo extends BaseRepo<DossierCheck, UUID> {

    /** Số dòng bằng số yêu cầu của một lần trích. */
    List<DossierCheck> findByCompanyIdAndBidIdOrderByPosition(UUID companyId, UUID bidId);

    @Modifying
    @Query("delete from DossierCheck c where c.companyId = :companyId and c.bidId = :bidId")
    void deleteOfBid(UUID companyId, UUID bidId);
}
