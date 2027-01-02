package vn.antova.aihub.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.InfoRequest;
import vn.antova.aihub.entity.InfoRequestStatus;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface InfoRequestRepo extends BaseRepo<InfoRequest, UUID> {

    Optional<InfoRequest> findByIdAndCompanyId(UUID id, UUID companyId);

    /** Mọi việc của một phiên. Một phiên có ít agent và ít lần hỏi, nên danh sách luôn ngắn. */
    List<InfoRequest> findByCompanyIdAndAgentSessionId(UUID companyId, UUID agentSessionId);

    Page<InfoRequest> findByCompanyIdAndStatusInOrderByCreatedAtDescIdDesc(
            UUID companyId, Collection<InfoRequestStatus> statuses, Pageable page);

    List<InfoRequest> findTop50ByCompanyIdAndBidIdOrderByCreatedAtDescIdDesc(UUID companyId, UUID bidId);
}
