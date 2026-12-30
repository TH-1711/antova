package vn.antova.company.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CapabilityResponse(
        UUID id, String kind, String name, String detail, BigDecimal amount, LocalDate expiresOn) {}
