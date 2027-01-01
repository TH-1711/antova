package vn.antova.agents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** bidId trống là hỏi chung, không kèm gói thầu. */
public record ConsultationRequest(
        @NotNull(message = "Chọn phòng muốn hỏi.") UUID departmentId,
        UUID bidId,
        @NotBlank(message = "Nhập câu hỏi.") @Size(max = 1000, message = "Câu hỏi tối đa 1000 ký tự.")
        String question) {}
