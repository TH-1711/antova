package vn.antova.forecast.logic;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.text.Texts;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.dto.SignalData;
import vn.antova.forecast.entity.DecisionReading;
import vn.antova.forecast.entity.DecisionSignal;
import vn.antova.forecast.entity.SignalTopic;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.entity.TenderDecision;
import vn.antova.forecast.repo.DecisionReadingRepo;
import vn.antova.forecast.repo.DecisionSignalRepo;
import vn.antova.forecast.repo.TenderDecisionRepo;

/** Những điều AI rút ra từ câu lý do: lưu, liệt kê và xóa. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DecisionSignalLogic {

    private static final int MAX_QUOTE = 1000;

    private static final Map<SignalTopic, Function<Tender, String>> MEANINGS = Map.of(
            SignalTopic.CATEGORY, t -> "Không muốn làm lĩnh vực " + t.getCategory(),
            SignalTopic.PROVINCE, t -> "Ngại địa bàn " + t.getProvince(),
            SignalTopic.INVESTOR, t -> "Ngại chủ đầu tư " + t.getInvestor(),
            SignalTopic.PRICE_LOW, t -> "Ngại gói từ " + TasteFilterLogic.money(t.getEstimatedPrice()) + " trở xuống",
            SignalTopic.PRICE_HIGH, t -> "Ngại gói từ " + TasteFilterLogic.money(t.getEstimatedPrice()) + " trở lên");

    private final DecisionReadingRepo readingRepo;
    private final DecisionSignalRepo signalRepo;
    private final TenderDecisionRepo decisionRepo;

    public DecisionSignalLogic(
            DecisionReadingRepo readingRepo, DecisionSignalRepo signalRepo, TenderDecisionRepo decisionRepo) {
        this.readingRepo = readingRepo;
        this.signalRepo = signalRepo;
        this.decisionRepo = decisionRepo;
    }

    public DecisionReading start(TenderDecision decision) {
        return readingRepo.save(new DecisionReading(decision.getCompanyId(), decision.getId(), Instant.now()));
    }

    /** Kết quả tới hai lần thì lần sau bị bỏ. Một tín hiệu sai mẫu là cả lần đọc không đáng tin. */
    public void complete(UUID readingId, AiMode mode, List<SignalData> signals) {
        var reading = readingRepo.findById(readingId).filter(DecisionReading::isPending).orElse(null);
        if (reading == null) {
            return;
        }
        var byTopic = new LinkedHashMap<SignalTopic, String>();
        for (var signal : signals) {
            var topic = topicOf(signal.topic());
            var quote = signal.quote() == null ? "" : Texts.clean(signal.quote());
            if (topic == null || quote.isEmpty() || quote.length() > MAX_QUOTE) {
                reading.fail("AI đọc lý do chưa đúng mẫu.");
                return;
            }
            byTopic.putIfAbsent(topic, quote);
        }
        var decision = decisionRepo.findById(reading.getDecisionId()).orElseThrow();
        var now = Instant.now();
        signalRepo.saveAll(byTopic.entrySet().stream()
                .map(e -> new DecisionSignal(decision, e.getKey(), e.getValue(), mode, now))
                .toList());
        reading.complete(mode);
    }

    public void fail(UUID readingId, String reason) {
        readingRepo.findById(readingId).filter(DecisionReading::isPending).ifPresent(r -> r.fail(reason));
    }

    /** Mọi điều đang đổi thứ hạng, mới nhất trước. */
    public List<DecisionSignal> active(UUID companyId) {
        return signalRepo.findActive(companyId, SignalTopic.tastes(), PageRequest.of(0, DecisionSignalRepo.LIMIT));
    }

    public void remove(UUID companyId, UUID id) {
        signalRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy điều đã hiểu này."))
                .remove(Instant.now());
    }

    /** topic phải là sở thích, như active trả về. */
    public String meaning(SignalTopic topic, Tender tender) {
        return MEANINGS.get(topic).apply(tender);
    }

    private static SignalTopic topicOf(String name) {
        return Arrays.stream(SignalTopic.values()).filter(t -> t.name().equals(name)).findFirst().orElse(null);
    }
}
