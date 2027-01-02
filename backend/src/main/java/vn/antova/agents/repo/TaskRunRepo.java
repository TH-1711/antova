package vn.antova.agents.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.RunFacts;
import vn.antova.agents.entity.TaskRun;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface TaskRunRepo extends BaseRepo<TaskRun, UUID> {

    List<TaskRun> findByCompanyIdAndTaskIdOrderBySeq(UUID companyId, UUID taskId);

    @Query("""
            select new vn.antova.agents.entity.RunFacts(r.taskId, t.brief.bidId, r.seq, r.factsVersion)
            from TaskRun r, Task t
            where t.id = r.taskId and r.companyId = :companyId and r.result is not null
            """)
    List<RunFacts> factsOfRuns(UUID companyId);
}
