package vn.antova.company.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CapabilityFactResponse(
        UUID id,
        String kind,
        String name,
        String detail,
        String field,
        BigDecimal value,
        String unit,
        LocalDate expiresOn,
        List<Evidence> evidence,
        List<String> missingDocs,
        boolean confirmed,
        Instant confirmedAt) {

    /** file là tên file, để hiển thị mà không phải tải danh sách file. */
    public record Evidence(UUID fileId, String file, int page) {}
}
