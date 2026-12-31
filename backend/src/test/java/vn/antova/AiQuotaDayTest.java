package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.antova.aihub.logic.AiQuotaLogic;
import vn.antova.aihub.repo.AiUsageRepo;

/** Ngày của hạn mức tính theo giờ Việt Nam, và số lượt lấy từ cấu hình. Đồng hồ giả, database thật của test. */
class AiQuotaDayTest extends ApiTestSupport {

    /** 23:59:59 ngày 31/12 ở Việt Nam. Ở UTC vẫn còn là 16:59:59 cùng ngày. */
    private static final Instant LAST_SECOND = Instant.parse("2026-12-31T16:59:59Z");

    @Autowired
    AiUsageRepo usageRepo;

    @Autowired
    PlatformTransactionManager transactions;

    @Autowired
    JdbcTemplate jdbc;

    private final UUID companyId = UUID.randomUUID();

    @BeforeEach
    void taoCongTy() {
        jdbc.update("insert into company (id, name) values (?, 'Hạn mức')", companyId);
    }

    @Test
    void sang0GioVietNamThiDungLaiDuoc() {
        take(1, LAST_SECOND);
        assertThatThrownBy(() -> take(1, LAST_SECOND)).hasMessageContaining("từ 0 giờ ngày 01/01/2027");
        assertThatCode(() -> take(1, LAST_SECOND.plusSeconds(1))).doesNotThrowAnyException();
        assertThatThrownBy(() -> take(1, LAST_SECOND.plusSeconds(1))).hasMessageContaining("02/01/2027");
    }

    /** Ngày UTC đổi lúc 7 giờ sáng Việt Nam, khi đó hạn mức không được tính lại. */
    @Test
    void sangNgayMoiTheoUtcThiChuaTinhLai() {
        take(1, Instant.parse("2026-12-31T23:59:59Z"));
        assertThatThrownBy(() -> take(1, Instant.parse("2027-01-01T00:00:00Z"))).hasMessageContaining("02/01/2027");
    }

    @Test
    void doiCauHinhThiHanMucDoiTheo() {
        take(2, LAST_SECOND);
        take(2, LAST_SECOND);
        assertThatThrownBy(() -> take(2, LAST_SECOND)).hasMessageContaining("đã dùng hết 2 lượt AI");
        assertThatCode(() -> take(3, LAST_SECOND)).doesNotThrowAnyException();
        assertThat(jdbc.queryForObject("select used from ai_usage where company_id = ?", Integer.class, companyId))
                .isEqualTo(3);
    }

    /** Dựng logic từ cấu hình như lúc ứng dụng khởi động, chỉ thay đồng hồ và con số. */
    private void take(int limit, Instant now) {
        new ApplicationContextRunner()
                .withPropertyValues("antova.ai.daily-limit=" + limit)
                .withBean(AiUsageRepo.class, () -> usageRepo)
                .withBean(Clock.class, () -> Clock.fixed(now, ZoneOffset.UTC))
                .withBean(AiQuotaLogic.class)
                .run(context -> new TransactionTemplate(transactions).executeWithoutResult(
                        tx -> context.getBean(AiQuotaLogic.class).takeOne(companyId)));
    }
}
