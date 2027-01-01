package vn.antova.company.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.company.entity.Capability;
import vn.antova.company.entity.CapabilityKind;

@Transactional(propagation = Propagation.MANDATORY)
public interface CapabilityRepo extends BaseRepo<Capability, UUID> {

    Optional<Capability> findByIdAndCompanyId(UUID id, UUID companyId);

    /** Số dòng đã bị chặn bởi CapabilityLogic.MAX_PER_KIND. */
    List<Capability> findByCompanyIdOrderByKindAscNameAscIdAsc(UUID companyId);

    List<Capability> findByCompanyIdAndKindOrderByNameAscIdAsc(UUID companyId, CapabilityKind kind);

    /** Chỉ các chỉ số, tức mục có field. */
    List<Capability> findByCompanyIdAndFieldNotNullOrderByKindAscNameAscIdAsc(UUID companyId);

    long countByCompanyIdAndKind(UUID companyId, CapabilityKind kind);
}
