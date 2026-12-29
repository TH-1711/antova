package vn.antova.aihub.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Requirement;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface RequirementRepo extends BaseRepo<Requirement, UUID> {

    List<Requirement> findByExtractionIdInOrderByPageNumberAscNameAsc(Collection<UUID> extractionIds);
}
