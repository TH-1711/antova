package vn.antova.forecast.repo;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.persistence.BaseRepo;
import vn.antova.forecast.dto.TenderCriteria;
import vn.antova.forecast.entity.ProcurementPlan;

@Transactional(propagation = Propagation.MANDATORY)
public interface ProcurementPlanRepo extends BaseRepo<ProcurementPlan, UUID> {

    /** Khớp khẩu vị, dự kiến từ tháng {@code from} trở đi và chưa có thông báo mời thầu. */
    @Query("select t from ProcurementPlan t where t.tenderId is null and t.expectedMonth >= :from and "
            + TenderRepo.ACCEPTED
            + " order by t.expectedMonth, t.planCode")
    Page<ProcurementPlan> searchUpcoming(LocalDate from, TenderCriteria criteria, Pageable pageable);
}
