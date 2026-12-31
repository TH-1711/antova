package vn.antova.aihub.repo;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.AiUsage;
import vn.antova.common.persistence.BaseRepo;

@Transactional(propagation = Propagation.MANDATORY)
public interface AiUsageRepo extends BaseRepo<AiUsage, UUID> {

    /** Tạo dòng của ngày nếu chưa có. Không dùng save: lỗi trùng sẽ làm hỏng transaction trên PostgreSQL. */
    @Modifying
    @Query(value = """
            insert into ai_usage (id, company_id, used_on, used) values (:id, :companyId, :day, 0)
            on conflict do nothing
            """, nativeQuery = true)
    void openDay(UUID id, UUID companyId, LocalDate day);

    /** So và tăng trong một câu lệnh, để hai yêu cầu cùng lúc không cùng lấy lượt cuối. Trả 0 khi đã hết lượt. */
    @Modifying
    @Query("""
            update AiUsage u set u.used = u.used + 1
            where u.companyId = :companyId and u.usedOn = :day and u.used < :limit
            """)
    int takeOne(UUID companyId, LocalDate day, int limit);
}
