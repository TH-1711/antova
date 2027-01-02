package vn.antova.agents.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** APPROVE là phù hợp, RETURN là yêu cầu chỉnh sửa, REJECT là không phù hợp. */
public record TaskReviewRequest(
        @NotNull @Pattern(regexp = "APPROVE|RETURN|REJECT", message = "Chọn quyết định.") String decision,
        @Size(max = 4000, message = "Ghi chú tối đa 4000 ký tự.") String comment) {}
