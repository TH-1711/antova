package vn.antova.riskradar.logic;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ConfirmedInput;
import vn.antova.riskradar.dto.AlertPlan;
import vn.antova.riskradar.dto.AlertsResponse;
import vn.antova.riskradar.dto.CheckResult;
import vn.antova.riskradar.dto.CheckThreshold;
import vn.antova.riskradar.dto.PackCheck;

/** Ghép điểm kiểm với yêu cầu, rồi đọc kết quả của core thành cảnh báo. Không lưu gì. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AlertLogic {

    private static final String PASSED = "dat";
    private static final String FAILED = "khong_dat";
    private static final String UNCLEAR = "chua_ro";
    private static final String REVERSED_NOTE = "HSMT yêu cầu chiều ngược với phép so của mẫu, cần đọc lại. ";

    /** Điểm kiểm theo chỉ số khớp yêu cầu cùng chỉ số; theo nhóm thì khớp yêu cầu cùng nhóm. */
    public List<AlertPlan.Match> match(List<PackCheck> checks, List<ConfirmedInput.Item> requirements) {
        return checks.stream()
                .flatMap(check -> requirements.stream()
                        .filter(r -> matches(check, r))
                        .map(r -> new AlertPlan.Match(check, r, threshold(check, r))))
                .toList();
    }

    /** Vì sao không có gì để kiểm. Chưa có điểm kiểm được báo trước. */
    public String emptyReason(List<PackCheck> checks, ConfirmedInput input) {
        if (checks.isEmpty()) {
            return "no_checks";
        }
        return input.requirements().isEmpty() ? "no_confirmed_requirements" : null;
    }

    public AlertsResponse report(AlertPlan plan, List<CheckResult> results) {
        var byId = results.stream()
                .collect(Collectors.toMap(CheckResult::id, Function.identity(), (first, second) -> first));
        var byCheck = plan.matches().stream().collect(Collectors.groupingBy(m -> m.check().templateId()));
        var alerts = plan.checks().stream()
                .filter(check -> byCheck.containsKey(check.templateId()))
                .map(check -> alert(check, findings(byCheck.get(check.templateId()), byId)))
                .filter(alert -> !alert.requirements().isEmpty())
                .toList();
        return new AlertsResponse(
                plan.bidId(), plan.category(), plan.packVersion(), byCheck.size(), plan.unconfirmed(),
                plan.emptyReason(), alerts);
    }

    private static boolean matches(PackCheck check, ConfirmedInput.Item r) {
        return check.metric() != null
                ? check.metric().equals(r.metric())
                : check.requirementGroup().equals(r.group());
    }

    /** Phép so lấy từ mẫu, ngưỡng lấy từ yêu cầu. Mẫu nhóm không có ngưỡng nên core trả chưa rõ. */
    private static CheckThreshold threshold(PackCheck check, ConfirmedInput.Item r) {
        var id = check.templateId() + ":" + r.id();
        if (check.metric() == null) {
            return new CheckThreshold(id, null, null, null, null, r.page(), r.severity());
        }
        var op = isReversed(check, r) ? null : check.op();
        return new CheckThreshold(id, check.metric(), op, r.value(), r.unit(), r.page(), r.severity());
    }

    /**
     * HSMT ghi chiều ngược với mẫu chỉ số (một bên >=, bên kia <=). So theo mẫu có thể ra đạt sai, nên gửi
     * phép so trống để core trả chưa rõ.
     */
    private static boolean isReversed(PackCheck check, ConfirmedInput.Item r) {
        var opposite = ">=".equals(check.op()) ? "<=" : ">=";
        return check.metric() != null && opposite.equals(r.op());
    }

    /** Các yêu cầu không đạt. */
    private static List<AlertsResponse.Finding> findings(
            List<AlertPlan.Match> matches, Map<String, CheckResult> results) {
        return matches.stream()
                .map(m -> finding(m, results.get(m.sent().id())))
                .filter(f -> !PASSED.equals(f.status()))
                .toList();
    }

    /** Core không trả dòng nào, hoặc trả trạng thái lạ, thì coi là chưa rõ, không coi là đạt. */
    private static AlertsResponse.Finding finding(AlertPlan.Match match, CheckResult result) {
        var r = match.requirement();
        var row = result != null ? result : new CheckResult(null, UNCLEAR, null, "Core chấm không trả kết quả.");
        var status = PASSED.equals(row.status()) || FAILED.equals(row.status()) ? row.status() : UNCLEAR;
        var reason = isReversed(match.check(), r) ? REVERSED_NOTE + row.reason() : row.reason();
        return new AlertsResponse.Finding(r.id(), r.name(), r.page(), r.quote(), status, row.severity(), reason);
    }

    private static AlertsResponse.Alert alert(PackCheck check, List<AlertsResponse.Finding> findings) {
        var failed = findings.stream().anyMatch(f -> FAILED.equals(f.status()));
        return new AlertsResponse.Alert(
                check.templateId(), check.title(), check.metric(), check.requirementGroup(), check.op(),
                failed ? FAILED : UNCLEAR, check.lossCaseId(), check.lossCaseTitle(), findings);
    }
}
