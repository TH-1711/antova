package vn.antova.riskradar.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.riskradar.entity.FieldPackVersion;

@Transactional(propagation = Propagation.MANDATORY)
public interface FieldPackVersionRepo extends BaseRepo<FieldPackVersion, UUID> {

    Optional<FieldPackVersion> findFirstByCompanyIdAndCategoryOrderByVersionDesc(UUID companyId, String category);

    Optional<FieldPackVersion> findByCompanyIdAndCategoryAndVersion(UUID companyId, String category, int version);

    /** Bản mới nhất của từng lĩnh vực đã có bản. */
    @Query("""
            select v from FieldPackVersion v
            where v.companyId = :companyId and v.category in :categories
              and v.version = (
                  select max(w.version) from FieldPackVersion w
                  where w.companyId = v.companyId and w.category = v.category)
            """)
    List<FieldPackVersion> findLatest(UUID companyId, Collection<String> categories);
}
