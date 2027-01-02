package vn.antova.forecast.repo;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.dto.DeadlineReminderResponse;
import vn.antova.forecast.entity.ClosingBid;
import vn.antova.forecast.entity.BidStatus;
import vn.antova.forecast.entity.DeadlineReminder;

@Transactional(propagation = Propagation.MANDATORY)
public interface DeadlineReminderRepo extends BaseRepo<DeadlineReminder, UUID> {

    /** Gói chưa nộp và đóng thầu trong khoảng này, của mọi công ty. Chỉ dùng cho việc nhắc chạy theo lịch. */
    @Query("""
            select new vn.antova.forecast.entity.ClosingBid(b, t.closingAt) from Bid b, Tender t
            where t.id = b.tenderId and b.status in :open and t.closingAt > :now and t.closingAt <= :until
            order by t.closingAt, b.id
            """)
    List<ClosingBid> closingBids(Collection<BidStatus> open, Instant now, Instant until, Pageable pageable);

    List<DeadlineReminder> findByBidIdIn(Collection<UUID> bidIds);

    /** Mốc gần hạn nhất của mỗi gói còn chưa nộp và chưa đóng. Gói đã NO GO thì không nhắc. */
    @Query("""
            select new vn.antova.forecast.dto.DeadlineReminderResponse(
                b.id, t.id, t.name, t.closingAt, min(r.daysMark))
            from DeadlineReminder r, Bid b, Tender t
            where r.companyId = :companyId and b.id = r.bidId and t.id = b.tenderId
              and b.status in :open and t.closingAt > :now and not
            """ + TenderDecisionRepo.BID_DECLINED + """
            group by b.id, t.id, t.name, t.closingAt
            order by t.closingAt, b.id
            """)
    List<DeadlineReminderResponse> current(
            UUID companyId, Collection<BidStatus> open, Instant now, Pageable pageable);
}
