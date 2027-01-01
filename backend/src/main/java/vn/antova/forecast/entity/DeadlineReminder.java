package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Đã nhắc một gói còn tối đa daysMark ngày. Mỗi mốc chỉ nhắc một lần. */
@Entity
@Table(name = "deadline_reminder")
public class DeadlineReminder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private int daysMark;
    private Instant createdAt;

    protected DeadlineReminder() {}

    public DeadlineReminder(UUID companyId, UUID bidId, int daysMark, Instant createdAt) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.daysMark = daysMark;
        this.createdAt = createdAt;
    }

    public UUID getBidId() {
        return bidId;
    }

    public int getDaysMark() {
        return daysMark;
    }
}
