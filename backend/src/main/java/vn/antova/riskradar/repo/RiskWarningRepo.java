package vn.antova.riskradar.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.riskradar.entity.RiskWarning;

@Transactional(propagation = Propagation.MANDATORY)
public interface RiskWarningRepo extends BaseRepo<RiskWarning, UUID> {

    List<RiskWarning> findByRiskScanIdInOrderByPageNumberAscIdAsc(Collection<UUID> scanIds);
}
