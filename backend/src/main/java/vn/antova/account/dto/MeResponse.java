package vn.antova.account.dto;

import java.util.UUID;
import vn.antova.account.entity.Role;

/** Như UserResponse, thêm mã mời. inviteCode chỉ có với ADMIN, người khác nhận null. */
public record MeResponse(
        UUID id,
        String fullName,
        String email,
        UUID companyId,
        String companyName,
        Role role,
        String inviteCode,
        UUID departmentId) {}
