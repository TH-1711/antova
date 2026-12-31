package vn.antova.aihub.dto;

import jakarta.validation.constraints.Size;
import vn.antova.common.text.Texts;

/**
 * Ô không gửi (null) thì giữ nguyên. field là chuỗi rỗng thì bỏ phân loại, confirmed bằng false là bỏ xác nhận.
 * Độ dài theo cột trong database.
 */
public record RequirementReviewRequest(
        @Size(min = 1, message = "Nhập tên yêu cầu.") @Size(max = 300, message = "Tên tối đa 300 ký tự.")
                String name,
        @Size(min = 1, message = "Nhập điều kiện.") @Size(max = 1000, message = "Điều kiện tối đa 1000 ký tự.")
                String condition,
        @KnownField(message = "Chọn loại yêu cầu có trong danh sách.") String field,
        Boolean confirmed) {

    /** Làm sạch trước khi kiểm tra. */
    public RequirementReviewRequest {
        name = clean(name);
        condition = clean(condition);
        field = clean(field);
    }

    /** Không gửi confirmed cũng là xác nhận. */
    public boolean confirms() {
        return !Boolean.FALSE.equals(confirmed);
    }

    private static String clean(String value) {
        return value == null ? null : Texts.clean(value);
    }
}
