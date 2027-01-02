package vn.antova.agents.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record HubRequest(
        @NotNull(message = "Chọn gói thầu.") UUID bidId,
        @NotEmpty(message = "Chọn ít nhất một phòng.") List<@NotNull @Valid Member> agents) {

    /** config để trống là chép cấu hình mẫu của công ty. */
    public record Member(@NotNull(message = "Chọn phòng.") UUID departmentId, @Valid AgentRequest config) {}
}
