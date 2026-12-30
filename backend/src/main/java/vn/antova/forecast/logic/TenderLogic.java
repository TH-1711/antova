package vn.antova.forecast.logic;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.repo.TenderRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TenderLogic {

    private final TenderRepo tenderRepo;

    public TenderLogic(TenderRepo tenderRepo) {
        this.tenderRepo = tenderRepo;
    }

    public Page<Tender> search(String keyword, String category, int page, int perPage) {
        return tenderRepo.search(likePattern(keyword), category.strip(), PageRequest.of(page - 1, perPage));
    }

    public Tender get(UUID id) {
        return tenderRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy gói thầu."));
    }

    public List<Tender> getAll(Collection<UUID> ids) {
        return tenderRepo.findByIdIn(ids);
    }

    /** Ký tự % và _ người dùng gõ phải được hiểu là chữ thường, không phải ký tự đại diện. */
    static String likePattern(String keyword) {
        var escaped = keyword.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
