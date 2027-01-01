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
import vn.antova.forecast.dto.TenderCriteria;
import vn.antova.forecast.entity.Tender;

@Transactional(propagation = Propagation.MANDATORY)
public interface TenderRepo extends BaseRepo<Tender, UUID> {

    String FOUND = """
            select t from Tender t
            where (:category = '' or t.category = :category)
              and (lower(t.name) like :pattern escape '!'
                or lower(t.code) like :pattern escape '!'
                or lower(t.investor) like :pattern escape '!')
            """;

    /**
     * Cùng luật với TasteFilterLogic.reasons, sửa một nơi thì sửa cả nơi kia.
     * ProcurementPlanRepo cũng dùng câu này: giữ alias t và tên trường category, province, estimatedPrice.
     */
    String ACCEPTED = """
            ((:#{#criteria.anyCategory()} = true or t.category in :#{#criteria.categories()})
              and (:#{#criteria.anyProvince()} = true or t.province in :#{#criteria.provinces()})
              and t.estimatedPrice between :#{#criteria.minPrice()} and :#{#criteria.maxPrice()})
            """;

    String ORDERED = " order by t.closingAt, t.id";

    List<Tender> findByIdIn(Collection<UUID> ids);

    List<Tender> findByCodeIn(Collection<String> codes);

    @Query(FOUND + " and " + ACCEPTED + ORDERED)
    Page<Tender> searchAccepted(String pattern, String category, TenderCriteria criteria, Pageable pageable);

    @Query(FOUND + " and not " + ACCEPTED + ORDERED)
    Page<Tender> searchRejected(String pattern, String category, TenderCriteria criteria, Pageable pageable);
}
