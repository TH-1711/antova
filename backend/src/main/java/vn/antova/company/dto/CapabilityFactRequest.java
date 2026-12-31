package vn.antova.company.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Một chỉ số năng lực. PUT thay toàn bộ, nên ô không gửi coi như để trống. */
public record CapabilityFactRequest(
        @NotBlank(message = "Chọn nhóm năng lực.") String kind,
        @NotBlank(message = "Nhập tên.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String name,
        @Size(max = 1000, message = "Mô tả tối đa 1000 ký tự.") String detail,
        @NotNull(message = "Chọn chỉ số.")
                @Size(max = 60, message = "Mã chỉ số tối đa 60 ký tự.")
                // Chặn độ dài ngay trong regex: @Size không ngăn @Pattern chạy, mà chuỗi rất dài làm tràn stack.
                @Pattern(regexp = "^(?=.{0,60}$)[a-z_]+(\\.[a-z_]+)+$", message = "Mã chỉ số không hợp lệ.")
                String field,
        @NotNull(message = "Nhập giá trị.")
                @PositiveOrZero(message = "Giá trị không được âm.")
                @Digits(integer = 18, fraction = 0, message = "Nhập số nguyên, tối đa 18 chữ số.")
                BigDecimal value,
        @Size(max = 20, message = "Đơn vị tối đa 20 ký tự.") String unit,
        LocalDate expiresOn,
        @Size(max = 20, message = "Tối đa 20 minh chứng.") List<@NotNull @Valid Evidence> evidence,
        @Size(max = 20, message = "Tối đa 20 giấy tờ còn thiếu.")
                List<@NotNull @Pattern(regexp = "^[a-z0-9_]+$", message = "Mã giấy tờ không hợp lệ.") String>
                        missingDocs) {

    /** Trang để trống là trang 1. */
    public record Evidence(
            @NotNull(message = "Chọn file.") UUID fileId,
            @Positive(message = "Số trang bắt đầu từ 1.") Integer page) {}

    /** Cả danh sách lưu trong một cột 500 ký tự, cách nhau bằng dấu phẩy. */
    @AssertTrue(message = "Danh sách giấy tờ còn thiếu quá dài.")
    public boolean isMissingDocsShortEnough() {
        return missingDocs == null
                || missingDocs.stream().map(String::valueOf).collect(Collectors.joining(",")).length() <= 500;
    }
}
