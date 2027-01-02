package vn.antova.riskradar.dto;

import java.util.List;
import java.util.UUID;
import vn.antova.aihub.dto.ConfirmedInput;
import vn.antova.aihub.dto.ScoreInput;

/** Việc phải chấm cho một gói: đọc xong trong transaction, rồi controller mới gửi cho core. */
public record AlertPlan(
        UUID bidId,
        UUID tenderId,
        String category,
        int packVersion,
        int unconfirmed,
        String emptyReason,
        List<PackCheck> checks,
        List<Match> matches,
        List<ScoreInput.Fact> facts) {

    /** Một yêu cầu khớp một điểm kiểm, kèm phép so gửi cho core. */
    public record Match(PackCheck check, ConfirmedInput.Item requirement, CheckThreshold sent) {}

    public List<CheckThreshold> thresholds() {
        return matches.stream().map(Match::sent).toList();
    }
}
