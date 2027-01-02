package vn.antova.agents.entity;

import java.util.UUID;

/** Người đại diện của một phòng trong một gói. ownerUserId trống là trưởng phòng. */
public record BidOwner(UUID bidId, UUID departmentId, UUID ownerUserId, boolean inTeam) {}
