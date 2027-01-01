package vn.antova.forecast.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Một lô gói thầu do cụm dữ liệu gửi sang. */
public record TenderImportRequest(@NotNull @Size(min = 1, max = 500) List<@NotNull @Valid Item> tenders) {

    public record Item(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 500) String name,
            @NotBlank @Size(max = 300) String investor,
            @NotBlank @Size(max = 50) String category,
            @NotBlank @Size(max = 100) String province,
            @NotNull @Positive BigDecimal estimatedPrice,
            @NotNull Instant closingAt) {}
}
