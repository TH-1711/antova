package vn.antova.aihub.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Yêu cầu cần chấm của một gói thầu, dossierId là ID gói. Khớp với Extract trong frontend/src/lib/scores.ts.
 * Chỉ nhận ID: tên, điều kiện, câu trích và facts gửi kèm đều bị bỏ qua, nội dung đọc lại từ database.
 */
@JsonNaming(SnakeCaseStrategy.class)
public record ScoreRequest(
        @NotNull(message = "Thiếu ID gói thầu.") UUID dossierId,
        @NotEmpty(message = "Chọn ít nhất một yêu cầu để chấm.")
                @Size(max = 500, message = "Mỗi lần chấm tối đa 500 yêu cầu.")
                List<@NotNull(message = "Yêu cầu không được để trống.") @Valid Item> requirements) {

    public record Item(@NotNull(message = "Thiếu ID yêu cầu.") UUID id) {}

    public List<UUID> requirementIds() {
        return requirements.stream().map(Item::id).toList();
    }
}
