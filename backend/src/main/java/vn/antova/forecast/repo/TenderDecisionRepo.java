package vn.antova.forecast.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.DecisionChoice;
import vn.antova.forecast.entity.TenderDecision;

@Transactional(propagation = Propagation.MANDATORY)
public interface TenderDecisionRepo extends BaseRepo<TenderDecision, UUID> {

    /** Quyết định d là dòng mới nhất của gói, tức là chưa bị đổi ý. Câu truy vấn dùng lại phải giữ alias d. */
    String CURRENT = """
            not exists (
                select 1 from TenderDecision later
                where later.companyId = d.companyId and later.tenderId = d.tenderId
                  and (later.createdAt > d.createdAt or (later.createdAt = d.createdAt and later.id > d.id)))
            """;

    /** Gói của bid b đang NO GO. Câu truy vấn dùng lại phải giữ alias b. */
    String BID_DECLINED = """
            exists (
                select 1 from TenderDecision d
                where d.companyId = b.companyId and d.tenderId = b.tenderId
                  and d.choice = vn.antova.forecast.entity.DecisionChoice.NO_GO and
            """ + CURRENT + ")";

    Optional<TenderDecision> findTop1ByCompanyIdAndTenderIdOrderByCreatedAtDescIdDesc(UUID companyId, UUID tenderId);

    List<TenderDecision> findTop20ByCompanyIdAndTenderIdOrderByCreatedAtDescIdDesc(UUID companyId, UUID tenderId);

    /** Các gói mà quyết định hiện tại là choice. */
    @Query("""
            select d from TenderDecision d
            where d.companyId = :companyId and d.choice = :choice and
            """ + CURRENT + """
            order by d.createdAt desc, d.id desc
            """)
    Page<TenderDecision> findCurrent(UUID companyId, DecisionChoice choice, Pageable pageable);
}
