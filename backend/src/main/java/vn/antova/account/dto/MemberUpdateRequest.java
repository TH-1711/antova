package vn.antova.account.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import vn.antova.account.entity.Role;

public record MemberUpdateRequest(@NotNull(message = "Chọn vai trò.") Role role, UUID departmentId) {}
