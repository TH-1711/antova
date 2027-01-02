package vn.antova.agents.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Bảng số liệu chốt cho gói. Bảng trống cũng chốt được. */
public record FactRequest(
        @NotNull(message = "Thiếu bảng số liệu.") @Size(max = 200, message = "Tối đa 200 mục.")
                List<@NotNull @Valid Item> items) {

    /** Có capabilityId thì chép từ kho năng lực, bỏ qua các trường còn lại. Nhập tay thì cần kind và name. */
    public record Item(
            UUID capabilityId,
            @Pattern(regexp = "PRODUCT|PERSONNEL|FINANCE|CONTRACT|DOCUMENT", message = "Loại năng lực không đúng.")
                    String kind,
            @Size(max = 200, message = "Tên tối đa 200 ký tự.") String name,
            @Size(max = 1000, message = "Mô tả tối đa 1000 ký tự.") String detail,
            @PositiveOrZero(message = "Số tiền không được âm.")
                    @Digits(integer = 18, fraction = 0, message = "Nhập số tiền là số nguyên, tối đa 18 chữ số.")
                    BigDecimal amount,
            LocalDate expiresOn) {}
}
