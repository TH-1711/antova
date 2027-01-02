package vn.antova.agents.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record BatchRequest(
        @NotEmpty(message = "Chọn ít nhất một task.") @Size(max = 100, message = "Tối đa 100 task một lần.")
                List<@NotNull UUID> taskIds) {}
