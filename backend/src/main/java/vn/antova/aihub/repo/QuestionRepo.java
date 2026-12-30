package vn.antova.aihub.repo;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Question;
import vn.antova.common.persistence.BidRunRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface QuestionRepo extends BidRunRepo<Question> {}
