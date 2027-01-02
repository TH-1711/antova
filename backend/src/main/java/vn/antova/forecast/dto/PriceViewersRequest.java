package vn.antova.forecast.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record PriceViewersRequest(@NotNull @Size(max = 200) List<@NotNull UUID> userIds) {}
