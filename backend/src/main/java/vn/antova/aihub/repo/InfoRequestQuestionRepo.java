package vn.antova.aihub.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.InfoRequestQuestion;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface InfoRequestQuestionRepo extends BaseRepo<InfoRequestQuestion, UUID> {

    List<InfoRequestQuestion> findByInfoRequestIdInOrderByInfoRequestIdAscSeqAsc(Collection<UUID> infoRequestIds);
}
