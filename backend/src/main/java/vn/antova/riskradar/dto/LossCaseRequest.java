package vn.antova.riskradar.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Bốn ô đầu đủ cho một ca nhập tay. Từ bidId trở đi dùng khi ghi lý do của gói đã trượt: chọn requirementId, hoặc tự
 * nhập tên và nhóm khi bước trích bỏ sót yêu cầu đó.
 */
public record LossCaseRequest(
        @NotBlank(message = "Nhập tên ca trượt.") @Size(max = 200, message = "Tên tối đa 200 ký tự.") String title,
        @NotBlank(message = "Chọn lĩnh vực.") @Size(max = 50, message = "Lĩnh vực tối đa 50 ký tự.") String category,
        @NotBlank(message = "Nhập lý do trượt.") @Size(max = 1000, message = "Lý do tối đa 1000 ký tự.") String reason,
        @NotBlank(message = "Nhập cách né lần sau.") @Size(max = 1000, message = "Cách né tối đa 1000 ký tự.")
                String lesson,
        UUID bidId,
        String cause,
        UUID requirementId,
        @Size(max = 300, message = "Tên yêu cầu tối đa 300 ký tự.") String requirementName,
        @Pattern(regexp = GROUPS, message = "Nhóm yêu cầu không hợp lệ.") String requirementGroup,
        Boolean missedClarification,
        @Valid Source source) {

    /** Chín nhóm mà ai-service gán khi trích, xem Group trong ai-service/app/requirements/criteria.py. */
    private static final String GROUPS =
            "hop_le|bao_dam_du_thau|tai_chinh|kinh_nghiem|nhan_su|ky_thuat|tien_do|bao_hanh|giay_to";

    public record Source(
            @NotBlank(message = "Nhập tên văn bản.") @Size(max = 300, message = "Tên văn bản tối đa 300 ký tự.")
                    String document,
            @Positive(message = "Số trang bắt đầu từ 1.") @Max(value = 99_999, message = "Số trang quá lớn.")
                    Integer page,
            @NotBlank(message = "Nhập câu nói vì sao trượt.") @Size(max = 2000, message = "Câu trích tối đa 2000 ký tự.")
                    String quote) {}
}
