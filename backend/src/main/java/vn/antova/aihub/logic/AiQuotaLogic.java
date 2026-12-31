package vn.antova.aihub.logic;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.repo.AiUsageRepo;
import vn.antova.common.web.ApiException;

/** Hạn mức AI thật mỗi ngày của một công ty. Ngày mới bắt đầu lúc 0 giờ Việt Nam. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AiQuotaLogic {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AiUsageRepo usageRepo;
    private final Clock clock;
    private final int dailyLimit;

    public AiQuotaLogic(AiUsageRepo usageRepo, Clock clock, @Value("${antova.ai.daily-limit}") int dailyLimit) {
        this.usageRepo = usageRepo;
        this.clock = clock;
        this.dailyLimit = dailyLimit;
    }

    public void takeOne(UUID companyId) {
        var today = LocalDate.ofInstant(clock.instant(), VIETNAM);
        usageRepo.openDay(UUID.randomUUID(), companyId, today);
        if (usageRepo.takeOne(companyId, today, dailyLimit) == 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ai_quota_exceeded",
                    "Công ty của bạn đã dùng hết %d lượt AI hôm nay. Bạn dùng lại được từ 0 giờ ngày %s (giờ Việt Nam)."
                            .formatted(dailyLimit, today.plusDays(1).format(DAY)));
        }
    }
}
