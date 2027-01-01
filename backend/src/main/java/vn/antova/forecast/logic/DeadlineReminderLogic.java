package vn.antova.forecast.logic;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.forecast.dto.DeadlineReminderResponse;
import vn.antova.forecast.entity.BidStatus;
import vn.antova.forecast.entity.DeadlineReminder;
import vn.antova.forecast.repo.DeadlineReminderRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DeadlineReminderLogic {

    /** Nhắc khi còn tối đa 7, 3 và 1 ngày. Xếp tăng dần. */
    private static final List<Integer> MARKS = List.of(1, 3, 7);

    private static final List<BidStatus> NOT_SUBMITTED = List.of(BidStatus.SAVED, BidStatus.PREPARING);

    /** Một lượt xử lý tối đa từng này gói, gói đóng sớm nhất trước. */
    private static final int BATCH = 1000;

    private static final int SHOWN = 20;

    private final DeadlineReminderRepo repo;

    public DeadlineReminderLogic(DeadlineReminderRepo repo) {
        this.repo = repo;
    }

    /** Chạy lại trong cùng một mốc không tạo thêm lời nhắc. Trả số lời nhắc mới. */
    public int remind(Instant now) {
        var until = now.plus(Duration.ofDays(MARKS.getLast()));
        var bids = repo.closingBids(NOT_SUBMITTED, now, until, PageRequest.of(0, BATCH));
        var sent = repo.findByBidIdIn(bids.stream().map(b -> b.bid().getId()).toList()).stream()
                .map(r -> r.getBidId() + ":" + r.getDaysMark())
                .collect(Collectors.toSet());
        var fresh = bids.stream()
                .map(b -> new DeadlineReminder(
                        b.bid().getCompanyId(), b.bid().getId(), markOf(now, b.closingAt()), now))
                .filter(r -> !sent.contains(r.getBidId() + ":" + r.getDaysMark()))
                .toList();
        repo.saveAll(fresh);
        return fresh.size();
    }

    public List<DeadlineReminderResponse> current(UUID companyId, Instant now) {
        return repo.current(companyId, NOT_SUBMITTED, now, PageRequest.of(0, SHOWN));
    }

    /** Mốc nhỏ nhất còn bao được thời gian còn lại. */
    static int markOf(Instant now, Instant closingAt) {
        var left = Duration.between(now, closingAt);
        return MARKS.stream()
                .filter(days -> left.compareTo(Duration.ofDays(days)) <= 0)
                .findFirst()
                .orElse(MARKS.getLast());
    }
}
