package vn.antova.agents.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** version bằng 0 là chưa chốt. */
public record FactResponse(int version, Instant confirmedAt, List<Item> items) {

    public record Item(
            UUID capabilityId, String kind, String name, String detail, BigDecimal amount, LocalDate expiresOn) {}
}
