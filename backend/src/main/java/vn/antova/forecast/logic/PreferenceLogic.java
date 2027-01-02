package vn.antova.forecast.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.forecast.dto.PreferenceResponse;
import vn.antova.forecast.dto.PreferenceVote;
import vn.antova.forecast.entity.DecisionChoice;
import vn.antova.forecast.entity.DecisionSignal;
import vn.antova.forecast.entity.SignalTopic;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.entity.TenderDecision;
import vn.antova.forecast.repo.DecisionSignalRepo;
import vn.antova.forecast.repo.TenderDecisionRepo;
import vn.antova.forecast.repo.TenderRepo;

/**
 * Cộng trừ điểm theo các lựa chọn trước của công ty. Không lưu điểm: tính lại mỗi lần đọc, nên bỏ NO GO hay xóa
 * một điều đã hiểu là điểm về đúng như cũ. Chỉ đổi thứ hạng, không bao giờ loại gói.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class PreferenceLogic {

    /** Tổng cộng trừ tối đa, để nhiều lần hiểu sai cũng không đẩy một gói tốt xuống đáy. */
    private static final int CAP = 20;

    /** Mỗi bên có sẵn hai phiếu, nên một lần chọn chỉ nhích khoảng 4 điểm. */
    private static final double PRIOR = 2;
    private static final double STRENGTH = 40;

    /** Một lần GO là một phiếu chia cho lĩnh vực, địa bàn và chủ đầu tư, vì không biết thích điều nào. */
    private static final double GO_SHARE = 1.0 / 3;

    private final DecisionSignalRepo signalRepo;
    private final TenderDecisionRepo decisionRepo;
    private final TenderRepo tenderRepo;

    public PreferenceLogic(
            DecisionSignalRepo signalRepo, TenderDecisionRepo decisionRepo, TenderRepo tenderRepo) {
        this.signalRepo = signalRepo;
        this.decisionRepo = decisionRepo;
        this.tenderRepo = tenderRepo;
    }

    /** Mọi ý kiến còn hiệu lực của công ty. Lấy một lần rồi dùng cho cả trang gói thầu. */
    public List<PreferenceVote> votes(UUID companyId) {
        var recent = PageRequest.of(0, DecisionSignalRepo.LIMIT);
        var disliked = signalRepo.findActive(companyId, SignalTopic.tastes(), recent);
        var joined = decisionRepo.findCurrent(companyId, DecisionChoice.GO, recent).getContent();
        var tenders = tendersOf(Stream.concat(
                disliked.stream().map(DecisionSignal::getTenderId), joined.stream().map(TenderDecision::getTenderId)));
        return Stream.concat(
                disliked.stream().map(s -> vote(s.getTopic().name(), tenders.get(s.getTenderId()))),
                joined.stream().map(d -> vote(null, tenders.get(d.getTenderId())))).toList();
    }

    public PreferenceResponse adjust(List<PreferenceVote> votes, Tender tender) {
        // Gói đang xét không tự bỏ phiếu cho mình.
        var others = votes.stream().filter(v -> !v.tenderId().equals(tender.getId())).toList();
        var reasons = new ArrayList<String>();
        int total = same(others, SignalTopic.CATEGORY, v -> v.category().equals(tender.getCategory()),
                        "lĩnh vực " + tender.getCategory(), reasons)
                + same(others, SignalTopic.PROVINCE, v -> v.province().equals(tender.getProvince()),
                        "địa bàn " + tender.getProvince(), reasons)
                + same(others, SignalTopic.INVESTOR, v -> v.investor().equalsIgnoreCase(tender.getInvestor()),
                        "chủ đầu tư này", reasons)
                + price(others, SignalTopic.PRICE_LOW,
                        v -> tender.getEstimatedPrice().compareTo(v.price()) <= 0, "giá thấp như gói này", reasons)
                + price(others, SignalTopic.PRICE_HIGH,
                        v -> tender.getEstimatedPrice().compareTo(v.price()) >= 0, "giá cao như gói này", reasons);
        return new PreferenceResponse(Math.clamp(total, -CAP, CAP), reasons);
    }

    private static int same(
            List<PreferenceVote> votes, SignalTopic topic, Predicate<PreferenceVote> alike, String what,
            List<String> reasons) {
        var alikeVotes = votes.stream().filter(alike).toList();
        var joined = alikeVotes.stream().filter(v -> v.topic() == null).count();
        return explain(joined, count(alikeVotes, topic), what, reasons);
    }

    /** GO không nói gì về giá, nên giá chỉ có phiếu chê. */
    private static int price(
            List<PreferenceVote> votes, SignalTopic topic, Predicate<PreferenceVote> alike, String what,
            List<String> reasons) {
        return explain(0, count(votes.stream().filter(alike).toList(), topic), what, reasons);
    }

    private static long count(List<PreferenceVote> votes, SignalTopic topic) {
        return votes.stream().filter(v -> topic.name().equals(v.topic())).count();
    }

    private static int explain(long joined, long refused, String what, List<String> reasons) {
        var yes = joined * GO_SHARE;
        var points = (int) Math.round(((yes + PRIOR) / (yes + refused + 2 * PRIOR) - 0.5) * STRENGTH);
        if (points < 0) {
            reasons.add("từng bỏ %d gói vì %s".formatted(refused, what));
        } else if (points > 0) {
            reasons.add("từng tham gia %d gói cùng %s".formatted(joined, what));
        }
        return points;
    }

    private Map<UUID, Tender> tendersOf(Stream<UUID> ids) {
        return tenderRepo.findByIdIn(ids.distinct().toList()).stream()
                .collect(Collectors.toMap(Tender::getId, Function.identity()));
    }

    private static PreferenceVote vote(String topic, Tender t) {
        return new PreferenceVote(
                topic, t.getId(), t.getCategory(), t.getProvince(), t.getInvestor(), t.getEstimatedPrice());
    }
}
