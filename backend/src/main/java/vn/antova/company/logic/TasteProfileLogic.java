package vn.antova.company.logic;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.company.dto.TasteProfileData;
import vn.antova.company.entity.TasteProfile;
import vn.antova.company.repo.CompanyRepo;
import vn.antova.company.repo.TasteProfileRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TasteProfileLogic {

    private final TasteProfileRepo tasteProfileRepo;
    private final CompanyRepo companyRepo;

    public TasteProfileLogic(TasteProfileRepo tasteProfileRepo, CompanyRepo companyRepo) {
        this.tasteProfileRepo = tasteProfileRepo;
        this.companyRepo = companyRepo;
    }

    public Optional<TasteProfile> find(UUID companyId) {
        return tasteProfileRepo.findById(companyId);
    }

    /** Body đã qua kiểm tra. Phần tử trùng bị bỏ, giữ thứ tự gửi lên. */
    public TasteProfile save(UUID companyId, TasteProfileData data) {
        // Khóa trước khi đọc: hai lần lưu cùng lúc của một công ty chạy lần lượt, kể cả lần lưu đầu tiên,
        // nên khẩu vị và lý do loại luôn thuộc cùng một lần lưu.
        companyRepo.lockById(companyId);
        var profile = find(companyId).orElseGet(() -> new TasteProfile(companyId));
        profile.declare(
                distinct(data.categories()), distinct(data.provinces()),
                whole(data.minPrice()), whole(data.maxPrice()));
        return tasteProfileRepo.save(profile);
    }

    private static List<String> distinct(List<String> values) {
        return values.stream().distinct().toList();
    }

    /** Đưa cách viết như 1e9 về số nguyên thường. */
    private static BigDecimal whole(BigDecimal price) {
        return price == null ? null : price.setScale(0);
    }
}
