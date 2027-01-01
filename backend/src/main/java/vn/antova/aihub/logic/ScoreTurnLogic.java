package vn.antova.aihub.logic;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.ScoreTurnAsked;
import vn.antova.aihub.dto.ScoreTurnProposal;
import vn.antova.aihub.entity.ScoreTurn;
import vn.antova.aihub.repo.ScoreTurnRepo;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.persistence.BidRunLogic;
import vn.antova.common.persistence.RunStatus;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ScoreTurnLogic extends BidRunLogic<ScoreTurn> {

    private static final int HISTORY = 5;
    private static final int MAX_REPLY = 4000;
    private static final int MAX_DIGITS = 18;

    /** Các cặp chỉ số và đơn vị nhận từ AI, khớp mục 6 của docs/agent-cham-ho-so/solution.md. */
    private static final Map<String, String> UNITS = Map.of(
            "finance.avg_revenue", "VND",
            "finance.net_worth", "VND",
            "contract.similar_value", "VND",
            "contract.similar_count", "hợp đồng",
            "personnel.key_count", "người");

    public ScoreTurnLogic(ScoreTurnRepo repo) {
        super(repo);
    }

    public ScoreTurn start(UUID companyId, UUID bidId, String message) {
        return insert(new ScoreTurn(companyId, bidId, message, Instant.now()));
    }

    public void requireConfirmed(Collection<?> confirmedRequirements) {
        if (confirmedRequirements.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "no_confirmed_requirement",
                    "Chưa có yêu cầu nào được xác nhận. Xác nhận yêu cầu rồi mới trao đổi được.");
        }
    }

    /** Các lượt xong gần nhất, cũ trước mới sau. */
    public List<ScoreTurn> history(UUID companyId, UUID bidId) {
        return list(companyId, bidId).stream()
                .filter(turn -> turn.getStatus() == RunStatus.DONE)
                .limit(HISTORY)
                .toList()
                .reversed();
    }

    /** Lời đáp dùng được mới lưu. Gợi ý và câu đang hỏi sai mẫu thì bỏ riêng, vẫn giữ lời đáp. */
    public void complete(
            UUID id, AiMode mode, String reply, ScoreTurnProposal proposal, ScoreTurnAsked asked,
            Collection<UUID> sentRequirements) {
        var turn = findPending(id).orElse(null);
        if (turn == null) {
            return;
        }
        if (mode == null || !isReadable(reply)) {
            turn.fail("AI trả lời không dùng được. Gửi lại tin nhắn.");
            return;
        }
        turn.complete(mode, reply);
        if (isUsable(proposal)) {
            turn.propose(proposal.field(), proposal.value(), proposal.unit());
        }
        keepAsked(turn, asked, sentRequirements);
    }

    private static boolean isReadable(String reply) {
        return reply != null && !reply.isBlank() && reply.length() <= MAX_REPLY;
    }

    /** Chỉ giữ khi đúng một yêu cầu đã gửi đi và đúng một chỉ số đã biết. */
    private static void keepAsked(ScoreTurn turn, ScoreTurnAsked asked, Collection<UUID> sentRequirements) {
        if (asked == null || asked.field() == null || !UNITS.containsKey(asked.field())) {
            return;
        }
        sentRequirements.stream()
                .filter(sent -> sent.toString().equals(asked.requirementId()))
                .findFirst()
                .ifPresent(sent -> turn.ask(sent, asked.field()));
    }

    private static boolean isUsable(ScoreTurnProposal proposal) {
        return proposal != null
                && proposal.field() != null
                && proposal.unit() != null
                && proposal.unit().equals(UNITS.get(proposal.field()))
                && isAmount(proposal.value());
    }

    /** Số nguyên không âm, vừa cột numeric(18, 0). */
    private static boolean isAmount(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            return false;
        }
        var plain = value.stripTrailingZeros();
        return plain.scale() <= 0 && plain.precision() - plain.scale() <= MAX_DIGITS;
    }
}
