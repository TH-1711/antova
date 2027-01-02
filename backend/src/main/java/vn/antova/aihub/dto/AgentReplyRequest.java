package vn.antova.aihub.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** version là bản người dùng đang xem, để không ai duyệt một bản họ chưa thấy. */
public record AgentReplyRequest(
        @NotBlank(message = "Chọn agent.") @Pattern(regexp = "[a-z_]{1,30}", message = "Agent không hợp lệ.")
        String agent,
        @NotBlank(message = "Chọn việc cần làm.")
        @Pattern(regexp = "APPROVE|RETURN|ANSWER|RETRY", message = "Việc cần làm không hợp lệ.")
        String action,
        @Min(value = 1, message = "Thiếu số bản đang xem.") int version,
        @Size(max = 2000, message = "Nội dung tối đa 2000 ký tự.") String text,
        Boolean acceptProblems) {

    /** Bỏ trống nghĩa là chưa đồng ý duyệt bản còn lỗi chặn. */
    public boolean acceptsProblems() {
        return Boolean.TRUE.equals(acceptProblems);
    }
}
