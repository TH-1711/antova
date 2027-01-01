package vn.antova.company.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import vn.antova.common.text.Texts;

/**
 * Khẩu vị gói thầu, dùng cho cả nhận vào và trả ra. Danh sách rỗng hay giá null là không giới hạn.
 * Giá nhận BigDecimal để số lẻ như 1.5 bị từ chối, không bị cắt thành số nguyên.
 */
@PriceRange
public record TasteProfileData(
        @NotNull(message = "Gửi danh sách lĩnh vực, để rỗng nếu không giới hạn.")
                @Size(max = 20, message = "Chọn tối đa 20 lĩnh vực.")
                List<
                                @NotBlank(message = "Lĩnh vực không được để trống.")
                                @Size(max = 50, message = "Lĩnh vực tối đa 50 ký tự.")
                                @Pattern(regexp = ONE_LINE, message = "Lĩnh vực không được xuống dòng.")
                                String>
                        categories,
        @NotNull(message = "Gửi danh sách địa bàn, để rỗng nếu không giới hạn.")
                @Size(max = 64, message = "Chọn tối đa 64 địa bàn.")
                List<
                                @NotBlank(message = "Địa bàn không được để trống.")
                                @Size(max = 100, message = "Địa bàn tối đa 100 ký tự.")
                                @Pattern(regexp = ONE_LINE, message = "Địa bàn không được xuống dòng.")
                                String>
                        provinces,
        @PositiveOrZero(message = "Giá thấp nhất không được âm.")
                @Digits(integer = 15, fraction = 0, message = "Nhập số tiền là số nguyên, tối đa 15 chữ số.")
                BigDecimal minPrice,
        @PositiveOrZero(message = "Giá cao nhất không được âm.")
                @Digits(integer = 15, fraction = 0, message = "Nhập số tiền là số nguyên, tối đa 15 chữ số.")
                BigDecimal maxPrice) {

    private static final String ONE_LINE = "[^\\r\\n]*";

    /** Cắt khoảng trắng trước khi kiểm tra, để phần tử chỉ có khoảng trắng bị coi là trống. */
    public TasteProfileData {
        categories = cleaned(categories);
        provinces = cleaned(provinces);
    }

    public static TasteProfileData empty() {
        return new TasteProfileData(List.of(), List.of(), null, null);
    }

    private static List<String> cleaned(List<String> values) {
        return values == null ? null : values.stream().map(v -> v == null ? null : Texts.clean(v)).toList();
    }
}
