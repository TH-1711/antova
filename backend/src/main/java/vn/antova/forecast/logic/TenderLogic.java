package vn.antova.forecast.logic;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.dto.TenderCriteria;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.repo.TenderRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TenderLogic {

    private final TenderRepo tenderRepo;

    public TenderLogic(TenderRepo tenderRepo) {
        this.tenderRepo = tenderRepo;
    }

    public Page<Tender> searchAccepted(
            String keyword, String category, TenderCriteria criteria, int page, int perPage) {
        return tenderRepo.searchAccepted(
                likePattern(keyword), category.strip(), criteria, PageRequest.of(page - 1, perPage));
    }

    public Page<Tender> searchRejected(
            String keyword, String category, TenderCriteria criteria, int page, int perPage) {
        return tenderRepo.searchRejected(
                likePattern(keyword), category.strip(), criteria, PageRequest.of(page - 1, perPage));
    }

    /** Mọi gói bị loại, để ghi lý do loại khi lưu khẩu vị. */
    public List<Tender> allRejected(TenderCriteria criteria) {
        return tenderRepo.searchRejected(likePattern(""), "", criteria, Pageable.unpaged()).getContent();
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
