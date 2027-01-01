package vn.antova.aihub.repo;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.ScoreTurn;
import vn.antova.common.persistence.BidRunRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface ScoreTurnRepo extends BidRunRepo<ScoreTurn> {}
