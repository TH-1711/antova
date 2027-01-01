package vn.antova.forecast.logic;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.dto.TasteProfileData;
import vn.antova.forecast.dto.RejectReason;
import vn.antova.forecast.dto.TenderCriteria;
import vn.antova.forecast.entity.Tender;
import vn.antova.forecast.entity.TenderRejection;
import vn.antova.forecast.repo.TenderRejectionRepo;

/**
 * Luật lọc cứng. Danh sách rỗng hay giá null là không giới hạn, giá đúng bằng min hoặc max vẫn đạt.
 * Cùng luật này được viết lại thành truy vấn ở TenderRepo.ACCEPTED, sửa một nơi thì sửa cả nơi kia.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TasteFilterLogic {

    /** Số lớn nhất của numeric(18, 0), nằm ngoài mọi giá gói nên thay được cho "không giới hạn". */
    private static final BigDecimal LIMIT = new BigDecimal("999999999999999999");

    /** Thay cho danh sách rỗng, vì in () không phải câu truy vấn hợp lệ. */
    private static final List<String> NONE = List.of("");

    private final TenderRejectionRepo tenderRejectionRepo;

    public TasteFilterLogic(TenderRejectionRepo tenderRejectionRepo) {
        this.tenderRejectionRepo = tenderRejectionRepo;
    }

    public TenderCriteria criteria(TasteProfileData profile) {
        var categories = profile.categories();
        var provinces = profile.provinces();
        return new TenderCriteria(
                categories.isEmpty(), categories.isEmpty() ? NONE : categories,
                provinces.isEmpty(), provinces.isEmpty() ? NONE : provinces,
                profile.minPrice() == null ? LIMIT.negate() : profile.minPrice(),
                profile.maxPrice() == null ? LIMIT : profile.maxPrice());
    }

    /** Thứ tự cố định: lĩnh vực, địa bàn, giá. Rỗng là gói đạt. */
    public List<RejectReason> reasons(TasteProfileData profile, Tender tender) {
        var reasons = new ArrayList<RejectReason>();
        if (!profile.categories().isEmpty() && !profile.categories().contains(tender.getCategory())) {
            reasons.add(new RejectReason("CATEGORY", "Lĩnh vực " + tender.getCategory() + " chưa được chọn"));
        }
        if (!profile.provinces().isEmpty() && !profile.provinces().contains(tender.getProvince())) {
            reasons.add(new RejectReason("PROVINCE", "Địa bàn " + tender.getProvince() + " chưa được chọn"));
        }
        addPriceReason(reasons, profile, tender.getEstimatedPrice());
        return reasons;
    }

    /** Thay toàn bộ lý do loại đã lưu của công ty bằng lý do của các gói đang bị loại. */
    public void replaceRejections(UUID companyId, TasteProfileData profile, List<Tender> rejected) {
        tenderRejectionRepo.deleteByCompanyId(companyId);
        var rows = rejected.stream()
                .flatMap(tender -> reasons(profile, tender).stream()
                        .map(r -> new TenderRejection(companyId, tender.getId(), r.code(), r.message())))
                .toList();
        tenderRejectionRepo.saveAll(rows);
    }

    private static void addPriceReason(List<RejectReason> reasons, TasteProfileData profile, BigDecimal price) {
        var min = profile.minPrice();
        var max = profile.maxPrice();
        if (min != null && price.compareTo(min) < 0) {
            reasons.add(new RejectReason("PRICE_LOW", "Giá gói thấp hơn mức " + money(min)));
        } else if (max != null && price.compareTo(max) > 0) {
            reasons.add(new RejectReason("PRICE_HIGH", "Giá gói cao hơn mức " + money(max)));
        }
    }

    /** Giống Intl vi-VN ở frontend, ví dụ 1.800.000.000 ₫. NumberFormat không dùng chung giữa các luồng. */
    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.of("vi", "VN")).format(amount);
    }
}
