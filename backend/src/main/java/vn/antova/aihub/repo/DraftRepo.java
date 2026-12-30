package vn.antova.aihub.repo;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Draft;
import vn.antova.common.persistence.BidRunRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface DraftRepo extends BidRunRepo<Draft> {}
