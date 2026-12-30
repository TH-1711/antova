package vn.antova.riskradar.repo;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BidRunRepo;
import vn.antova.riskradar.entity.RiskScan;

@Transactional(propagation = Propagation.MANDATORY)
public interface RiskScanRepo extends BidRunRepo<RiskScan> {}
