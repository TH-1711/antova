package vn.antova.forecast.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.Tender;

@Transactional(propagation = Propagation.MANDATORY)
public interface TenderRepo extends BaseRepo<Tender, UUID> {

    List<Tender> findByIdIn(Collection<UUID> ids);

    List<Tender> findByCodeIn(Collection<String> codes);

    @Query("""
            select t from Tender t
            where (:category = '' or t.category = :category)
              and (lower(t.name) like :pattern escape '!'
                or lower(t.code) like :pattern escape '!'
                or lower(t.investor) like :pattern escape '!')
            order by t.closingAt, t.id
            """)
    Page<Tender> search(String pattern, String category, Pageable pageable);
}
