package vn.antova.forecast.logic;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.forecast.dto.TenderCriteria;
import vn.antova.forecast.entity.FieldPackItem;
import vn.antova.forecast.entity.ProcurementPlan;
import vn.antova.forecast.repo.FieldPackItemRepo;
import vn.antova.forecast.repo.ProcurementPlanRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class EarlyAlertLogic {

    /** Backend chạy theo UTC, còn "tháng hiện tại" của kế hoạch tính theo giờ Việt Nam. */
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ProcurementPlanRepo procurementPlanRepo;
    private final FieldPackItemRepo fieldPackItemRepo;

    public EarlyAlertLogic(ProcurementPlanRepo procurementPlanRepo, FieldPackItemRepo fieldPackItemRepo) {
        this.procurementPlanRepo = procurementPlanRepo;
        this.fieldPackItemRepo = fieldPackItemRepo;
    }

    public Page<ProcurementPlan> upcoming(TenderCriteria criteria, int page, int perPage) {
        var thisMonth = LocalDate.now(VIETNAM).withDayOfMonth(1);
        return procurementPlanRepo.searchUpcoming(thisMonth, criteria, PageRequest.of(page - 1, perPage));
    }

    /** Việc cần chuẩn bị của mọi lĩnh vực trong trang, lấy một lần rồi gom theo lĩnh vực. */
    public Map<String, List<FieldPackItem>> preparations(Collection<ProcurementPlan> plans) {
        if (plans.isEmpty()) {
            return Map.of();
        }
        var categories = plans.stream().map(ProcurementPlan::getCategory).distinct().toList();
        return fieldPackItemRepo.findByCategoryInOrderBySortOrder(categories).stream()
                .collect(Collectors.groupingBy(FieldPackItem::getCategory));
    }
}
