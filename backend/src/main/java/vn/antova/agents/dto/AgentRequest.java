package vn.antova.agents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AgentRequest(
        @NotBlank(message = "Nhập tên agent.") @Size(max = 100, message = "Tên tối đa 100 ký tự.") String name,
        @NotBlank(message = "Chọn icon.") String icon,
        @NotBlank(message = "Nhập mô tả nghiệp vụ.") @Size(max = 1000, message = "Mô tả tối đa 1000 ký tự.")
        String description,
        @NotNull List<String> actions,
        @NotNull List<String> dataScopes,
        @NotNull List<String> tools,
        @NotNull List<String> steps,
        @NotNull @Size(max = 4000, message = "Rule tối đa 4000 ký tự.") String rules,
        UUID ownerUserId,
        @NotNull Boolean enabled) {}
