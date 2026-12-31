package vn.antova.account.dto;

import java.util.UUID;
import vn.antova.account.entity.Role;

public record UserResponse(UUID id, String fullName, String email, UUID companyId, String companyName, Role role) {}
