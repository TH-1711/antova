package vn.antova.forecast.dto;

import jakarta.validation.constraints.NotBlank;

public record BidStatusRequest(@NotBlank(message = "Chọn trạng thái.") String status) {}
