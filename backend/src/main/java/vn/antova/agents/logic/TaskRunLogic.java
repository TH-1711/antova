package vn.antova.agents.logic;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.BidFact;
import vn.antova.agents.entity.RunFacts;
import vn.antova.agents.entity.Task;
import vn.antova.agents.entity.TaskRun;
import vn.antova.agents.repo.BidFactRepo;
import vn.antova.agents.repo.TaskRunRepo;

/** Lịch sử lần chạy của task. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskRunLogic {

    private final TaskRunRepo runRepo;
    private final BidFactRepo factRepo;

    public TaskRunLogic(TaskRunRepo runRepo, BidFactRepo factRepo) {
        this.runRepo = runRepo;
        this.factRepo = factRepo;
    }

    public List<TaskRun> runs(Task task) {
        return runRepo.findByCompanyIdAndTaskIdOrderBySeq(task.getCompanyId(), task.getId());
    }

    public void start(Task task, String author, String config) {
        runRepo.save(new TaskRun(task, runs(task).size() + 1, true, author, config, factsVersion(task)));
    }

    /** Ghi vào lượt AI đang mở. */
    public void finish(Task task, String result, String aiMode) {
        runs(task).stream()
                .filter(run -> run.isByAi() && run.getResult() == null)
                .reduce((first, second) -> second)
                .ifPresent(run -> run.finish(result, aiMode));
    }

    public void submitted(Task task, String author, String result) {
        var run = new TaskRun(task, runs(task).size() + 1, false, author, null, factsVersion(task));
        run.finish(result, null);
        runRepo.save(run);
    }

    /** Task mà lần chạy gần nhất dùng bảng số liệu cũ hơn bảng đang chốt của gói. */
    public Set<UUID> outdated(UUID companyId) {
        var current = factRepo.findByCompanyIdAndKindIsNull(companyId).stream()
                .collect(Collectors.toMap(BidFact::getBidId, BidFact::getVersion));
        Map<UUID, RunFacts> latest = runRepo.factsOfRuns(companyId).stream()
                .collect(Collectors.toMap(RunFacts::taskId, Function.identity(),
                        BinaryOperator.maxBy((a, b) -> Integer.compare(a.seq(), b.seq()))));
        return latest.values().stream()
                .filter(run -> run.factsVersion() < current.getOrDefault(run.bidId(), 0))
                .map(RunFacts::taskId)
                .collect(Collectors.toSet());
    }

    private int factsVersion(Task task) {
        return factRepo.findByCompanyIdAndBidId(task.getCompanyId(), task.getBrief().bidId()).stream()
                .filter(BidFact::isHeader)
                .mapToInt(BidFact::getVersion)
                .findFirst().orElse(0);
    }
}
