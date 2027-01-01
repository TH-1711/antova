package vn.antova.account.dto;

import java.util.UUID;
import vn.antova.account.entity.Role;

/** Một người trong công ty. departmentId trống là chưa được xếp phòng. */
public record MemberResponse(UUID id, String fullName, String email, Role role, UUID departmentId) {}
