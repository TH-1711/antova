package vn.antova.company.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.entity.CapabilityEvidence;

@Transactional(propagation = Propagation.MANDATORY)
public interface CapabilityEvidenceRepo extends BaseRepo<CapabilityEvidence, UUID> {

    List<CapabilityEvidence> findByCompanyIdAndCapabilityIdIn(UUID companyId, Collection<UUID> capabilityIds);

    boolean existsByCompanyIdAndCapabilityId(UUID companyId, UUID capabilityId);

    boolean existsByCompanyIdAndFileId(UUID companyId, UUID fileId);

    @Modifying
    @Query("delete from CapabilityEvidence e where e.companyId = :companyId and e.capabilityId = :capabilityId")
    void deleteOfCapability(UUID companyId, UUID capabilityId);
}
