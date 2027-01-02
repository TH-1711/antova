package vn.antova.forecast.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AcceptedTenderResponse(
        UUID id,
        String code,
        String name,
        String investor,
        String category,
        String province,
        BigDecimal estimatedPrice,
        Instant closingAt,
        PreferenceResponse preference) {}
