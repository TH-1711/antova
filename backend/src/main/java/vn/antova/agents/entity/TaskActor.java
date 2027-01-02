package vn.antova.agents.entity;

import java.util.Map;
import java.util.UUID;

/**
 * Người đang thao tác trên task. departmentId trống là chưa được xếp phòng.
 * owners là người phụ trách được chỉ định của từng phòng, phòng không có trong đó thì trưởng phòng đại diện.
 */
public record TaskActor(
        UUID userId, String name, boolean admin, boolean lead, UUID departmentId, Map<UUID, UUID> owners) {

    /** Có phải người đại diện của phòng này. */
    public boolean represents(UUID department) {
        var owner = owners.get(department);
        return owner != null ? owner.equals(userId) : lead && department.equals(departmentId);
    }
}
