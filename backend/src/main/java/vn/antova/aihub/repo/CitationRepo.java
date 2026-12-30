package vn.antova.aihub.repo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.Citation;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface CitationRepo extends BaseRepo<Citation, UUID> {

    List<Citation> findByDraftIdInOrderByPageNumberAscIdAsc(Collection<UUID> draftIds);

    List<Citation> findByQuestionIdInOrderByPageNumberAscIdAsc(Collection<UUID> questionIds);
}
