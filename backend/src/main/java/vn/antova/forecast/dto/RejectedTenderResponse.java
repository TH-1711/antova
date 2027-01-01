package vn.antova.forecast.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RejectedTenderResponse(
        UUID id,
        String code,
        String name,
        String investor,
        String category,
        String province,
        BigDecimal estimatedPrice,
        Instant closingAt,
        List<RejectReason> reasons) {}
