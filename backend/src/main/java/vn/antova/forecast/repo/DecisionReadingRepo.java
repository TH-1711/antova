package vn.antova.forecast.repo;

import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.entity.DecisionReading;

@Transactional(propagation = Propagation.MANDATORY)
public interface DecisionReadingRepo extends BaseRepo<DecisionReading, UUID> {}
