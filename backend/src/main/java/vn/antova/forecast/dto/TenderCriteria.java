package vn.antova.forecast.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Khẩu vị đã đổi thành tham số truy vấn: không giá trị nào null, không danh sách nào rỗng.
 * Cờ any bật nghĩa là tiêu chí đó không giới hạn.
 */
public record TenderCriteria(
        boolean anyCategory,
        List<String> categories,
        boolean anyProvince,
        List<String> provinces,
        BigDecimal minPrice,
        BigDecimal maxPrice) {}
