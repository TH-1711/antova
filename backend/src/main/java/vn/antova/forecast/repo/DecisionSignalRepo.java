package vn.antova.forecast.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.DecisionSignal;
import vn.antova.forecast.entity.SignalTopic;

@Transactional(propagation = Propagation.MANDATORY)
public interface DecisionSignalRepo extends BaseRepo<DecisionSignal, UUID> {

    /** Số tín hiệu gần nhất được tính điểm. Danh sách cho người dùng xem phải dùng đúng số này, để điều gì cũng xóa được. */
    int LIMIT = 200;

    Optional<DecisionSignal> findByIdAndCompanyId(UUID id, UUID companyId);

    /** Chỉ tín hiệu của quyết định còn hiệu lực: bỏ NO GO hay ghi lại lý do khác thì tín hiệu cũ hết tác dụng. */
    @Query("""
            select s from DecisionSignal s, TenderDecision d
            where s.companyId = :companyId and s.removedAt is null and s.topic in :topics
              and d.id = s.decisionId and
            """ + TenderDecisionRepo.CURRENT + """
            order by s.createdAt desc, s.id desc
            """)
    List<DecisionSignal> findActive(UUID companyId, Collection<SignalTopic> topics, Pageable pageable);
}
