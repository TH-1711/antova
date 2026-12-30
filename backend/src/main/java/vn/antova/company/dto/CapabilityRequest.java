package vn.antova.company.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CapabilityRequest(
        @NotBlank(message = "Nhập tên.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String name,
        @Size(max = 1000, message = "Mô tả tối đa 1000 ký tự.") String detail,
        @PositiveOrZero(message = "Số tiền không được âm.")
                @Digits(integer = 18, fraction = 0, message = "Nhập số tiền là số nguyên, tối đa 18 chữ số.")
                BigDecimal amount,
        LocalDate expiresOn) {}
