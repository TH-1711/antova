package vn.antova.forecast.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.PriceViewer;

@Transactional(propagation = Propagation.MANDATORY)
public interface PriceViewerRepo extends BaseRepo<PriceViewer, UUID> {

    List<PriceViewer> findByCompanyIdAndBidId(UUID companyId, UUID bidId);
}
