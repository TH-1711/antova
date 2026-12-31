package vn.antova.bench;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.logic.RevenueLogic;
import vn.antova.aihub.logic.ScoreLogic;
import vn.antova.aihub.logic.ThresholdLogic;
import vn.antova.bench.BenchData.Dossier;
import vn.antova.bench.BenchData.Requirement;

/**
 * Nối ScoreLogic đang chạy trong ứng dụng vào bộ đo.
 *
 * <p>Ánh xạ: label thành name, condition và quote giữ nguyên, page giữ nguyên, severity luôn "Gây loại",
 * coi như đã xác nhận. ScoreLogic không nhận field, facts hay documents, chỉ so với Năng lực công ty. Dữ liệu
 * đo không có mục năng lực nào (doanh thu, hợp đồng), nên danh sách năng lực để trống.
 */
final class CurrentRuleGrader implements Grader {

    static final String GENERIC_ACTION = "bạn cần tự đối chiếu";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);
    private static final Pattern ASKS_USER = Pattern.compile("bạn cần .+$");

    private final ScoreLogic logic = new ScoreLogic(new ThresholdLogic(), new RevenueLogic());

    @Override
    public String name() {
        return "ScoreLogic hiện tại";
    }

    @Override
    public List<Verdict> grade(Dossier dossier, List<Requirement> requirements) {
        var asked = requirements.stream().map(CurrentRuleGrader::toResponse).toList();
        var ids = asked.stream().map(RequirementResponse::id).toList();
        var results = logic.score(UUID.randomUUID(), ids, asked, List.of(), TODAY).results();
        return results.stream()
                .map(result -> toVerdict(requirements.get(ids.indexOf(result.requirementId())).id(), result))
                .toList();
    }

    private static RequirementResponse toResponse(Requirement r) {
        return new RequirementResponse(
                UUID.randomUUID(), r.label(), r.condition(), r.page(), r.quote(), "Gây loại", null, true,
                false, null, null, null);
    }

    /** Việc cần làm là giấy còn thiếu. Không có thì lấy câu "bạn cần ..." trong lý do. */
    private static Verdict toVerdict(String requirementId, ScoreResponse.Result result) {
        var action = String.join(", ", result.missingDocs());
        if (action.isEmpty()) {
            var asks = ASKS_USER.matcher(result.reason());
            action = asks.find() ? asks.group() : "";
        }
        return new Verdict(requirementId, result.status(), result.reason(), action);
    }
}
