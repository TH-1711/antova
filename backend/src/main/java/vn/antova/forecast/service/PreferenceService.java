package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.PreferenceSignalResponse;
import vn.antova.forecast.dto.SignalData;
import vn.antova.forecast.entity.DecisionSignal;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.logic.DecisionSignalLogic;
import vn.antova.forecast.logic.TenderLogic;

@Service
@Transactional
public class PreferenceService {

    private final DecisionSignalLogic signalLogic;
    private final TenderLogic tenderLogic;

    public PreferenceService(DecisionSignalLogic signalLogic, TenderLogic tenderLogic) {
        this.signalLogic = signalLogic;
        this.tenderLogic = tenderLogic;
    }

    @Transactional(readOnly = true)
    public List<PreferenceSignalResponse> list(CurrentUser user) {
        var signals = signalLogic.active(user.companyId());
        var tenders = tenderLogic.getAll(signals.stream().map(DecisionSignal::getTenderId).distinct().toList())
                .stream().collect(Collectors.toMap(Tender::getId, Function.identity()));
        return signals.stream().map(s -> toResponse(s, tenders.get(s.getTenderId()))).toList();
    }

    public void remove(CurrentUser user, UUID id) {
        signalLogic.remove(user.companyId(), id);
    }

    /** Job gọi khi AI trả kết quả. */
    public void complete(UUID readingId, AiMode mode, List<SignalData> signals) {
        signalLogic.complete(readingId, mode, signals);
    }

    /** Job gọi khi AI lỗi. reason trống khi không có lời giải thích cho người dùng. */
    public void fail(UUID readingId, String reason) {
        signalLogic.fail(readingId, reason);
    }

    private PreferenceSignalResponse toResponse(DecisionSignal s, Tender tender) {
        return new PreferenceSignalResponse(
                s.getId(), signalLogic.meaning(s.getTopic(), tender), s.getQuote(), tender.getId(), tender.getName(),
                s.getAiMode().name(), s.getCreatedAt());
    }
}
