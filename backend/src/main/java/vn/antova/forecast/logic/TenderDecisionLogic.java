package vn.antova.forecast.logic;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.text.Texts;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.entity.BidStatus;
import vn.antova.forecast.entity.DecisionChoice;
import vn.antova.forecast.entity.TenderDecision;
import vn.antova.forecast.repo.TenderDecisionRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TenderDecisionLogic {

    private final TenderDecisionRepo decisionRepo;

    public TenderDecisionLogic(TenderDecisionRepo decisionRepo) {
        this.decisionRepo = decisionRepo;
    }

    /** Mới nhất trước, nên dòng đầu là quyết định hiện tại. */
    public List<TenderDecision> history(UUID companyId, UUID tenderId) {
        return decisionRepo.findTop20ByCompanyIdAndTenderIdOrderByCreatedAtDescIdDesc(companyId, tenderId);
    }

    public Page<TenderDecision> declined(UUID companyId, int page, int perPage) {
        return decisionRepo.findCurrent(companyId, DecisionChoice.NO_GO, PageRequest.of(page - 1, perPage));
    }

    /**
     * NO GO đang có mà lần này để trống lý do, hoặc ghi lại y như cũ, thì giữ dòng cũ. Nhờ vậy bấm đúp không gọi AI
     * hai lần, và đồng nghiệp bấm sau không xóa mất lý do đã ghi. Trống nghĩa là phải thêm dòng mới.
     */
    public Optional<TenderDecision> alreadyDeclined(UUID companyId, UUID tenderId, String reason) {
        var text = cleaned(reason);
        return latest(companyId, tenderId)
                .filter(d -> d.getChoice() == DecisionChoice.NO_GO)
                .filter(d -> text == null || text.equals(d.getReason()));
    }

    public TenderDecision decline(CurrentUser user, UUID tenderId, String reason) {
        return add(user, tenderId, DecisionChoice.NO_GO, cleaned(reason));
    }

    /** Gói đang tham gia thì giữ nguyên GO, để bấm nhầm ở trang cũ không xóa quyết định mới. */
    public void undoDecline(CurrentUser user, UUID tenderId) {
        if (current(user.companyId(), tenderId) == DecisionChoice.NO_GO) {
            add(user, tenderId, DecisionChoice.UNDO, null);
        }
    }

    /** Về chưa quyết định. Chưa quyết định sẵn rồi thì không ghi gì. */
    public void clear(CurrentUser user, UUID tenderId) {
        if (current(user.companyId(), tenderId) != DecisionChoice.UNDO) {
            add(user, tenderId, DecisionChoice.UNDO, null);
        }
    }

    /** Soạn hồ sơ nghĩa là đã tham gia, lùi về đã lưu nghĩa là quyết lại. Nộp, trúng, trượt không phải quyết định. */
    public void follow(CurrentUser user, Bid bid) {
        if (bid.getStatus() == BidStatus.SAVED) {
            clear(user, bid.getTenderId());
        } else if (bid.getStatus() == BidStatus.PREPARING
                && current(user.companyId(), bid.getTenderId()) != DecisionChoice.GO) {
            add(user, bid.getTenderId(), DecisionChoice.GO, null);
        }
    }

    private DecisionChoice current(UUID companyId, UUID tenderId) {
        return latest(companyId, tenderId).map(TenderDecision::getChoice).orElse(DecisionChoice.UNDO);
    }

    private Optional<TenderDecision> latest(UUID companyId, UUID tenderId) {
        return decisionRepo.findTop1ByCompanyIdAndTenderIdOrderByCreatedAtDescIdDesc(companyId, tenderId);
    }

    private static String cleaned(String reason) {
        var text = reason == null ? "" : Texts.clean(reason);
        return text.isEmpty() ? null : text;
    }

    private TenderDecision add(CurrentUser user, UUID tenderId, DecisionChoice choice, String reason) {
        return decisionRepo.save(
                new TenderDecision(user.companyId(), tenderId, user.userId(), choice, reason, Instant.now()));
    }
}
