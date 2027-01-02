package vn.antova.agents.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Một số liệu của gói. capabilityId trống là nhập tay. Giá trị được chép, kho năng lực đổi sau không đổi theo. */
public record FactValue(
        UUID capabilityId, String kind, String name, String detail, BigDecimal amount, LocalDate expiresOn) {}
