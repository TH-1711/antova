package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Mỗi công ty một dòng. Danh sách lưu dạng chuỗi nối bằng xuống dòng, phần tử không được chứa xuống dòng. */
@Entity
@Table(name = "taste_profile")
public class TasteProfile {

    private static final String SEPARATOR = "\n";

    @Id
    private UUID companyId;

    private String categories;
    private String provinces;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private Instant updatedAt;

    protected TasteProfile() {}

    public TasteProfile(UUID companyId) {
        this.companyId = companyId;
    }

    public void declare(List<String> categories, List<String> provinces, BigDecimal minPrice, BigDecimal maxPrice) {
        this.categories = String.join(SEPARATOR, categories);
        this.provinces = String.join(SEPARATOR, provinces);
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.updatedAt = Instant.now();
    }

    public List<String> getCategories() {
        return split(categories);
    }

    public List<String> getProvinces() {
        return split(provinces);
    }

    public BigDecimal getMinPrice() {
        return minPrice;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    private static List<String> split(String joined) {
        return joined.isEmpty() ? List.of() : List.of(joined.split(SEPARATOR));
    }
}
