package vn.antova.aihub.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.TenderDocument;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface TenderDocumentRepo extends BaseRepo<TenderDocument, UUID> {

    Optional<TenderDocument> findByCompanyIdAndTenderId(UUID companyId, UUID tenderId);
}
