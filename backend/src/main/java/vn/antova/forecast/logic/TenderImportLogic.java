package vn.antova.forecast.logic;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.forecast.dto.TenderImportRequest;
import vn.antova.forecast.dto.TenderImportResponse;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.repo.TenderRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TenderImportLogic {

    private final TenderRepo tenderRepo;

    public TenderImportLogic(TenderRepo tenderRepo) {
        this.tenderRepo = tenderRepo;
    }

    /** Gói đã có thì cập nhật theo mã, giữ nguyên ID để hồ sơ dự thầu đang trỏ tới không hỏng. Không xóa gói nào. */
    public TenderImportResponse importAll(List<TenderImportRequest.Item> items) {
        Map<String, TenderImportRequest.Item> latest = new LinkedHashMap<>();
        items.forEach(item -> latest.put(item.code().strip(), item));
        Map<String, Tender> known = tenderRepo.findByCodeIn(latest.keySet()).stream()
                .collect(Collectors.toMap(Tender::getCode, Function.identity()));
        latest.forEach((code, item) -> {
            var tender = known.containsKey(code) ? known.get(code) : new Tender(code);
            tender.describe(
                    item.name(), item.investor(), item.category(), item.province(),
                    item.estimatedPrice(), item.closingAt());
            tenderRepo.save(tender);
        });
        return new TenderImportResponse(latest.size() - known.size(), known.size());
    }
}
