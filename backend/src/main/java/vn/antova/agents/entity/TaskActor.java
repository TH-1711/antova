package vn.antova.agents.entity;

import java.util.Map;
import java.util.UUID;

/**
 * Người đang thao tác trên task. departmentId trống là chưa được xếp phòng.
 * owners là người phụ trách trong cấu hình mẫu, dùng cho gói chưa có Hub. hubs là người đại diện theo từng gói
 * đã có Hub. Phòng không có người chỉ định thì trưởng phòng đại diện.
 */
public record TaskActor(UUID userId, String name, boolean admin, boolean lead, UUID departmentId,
        Map<UUID, UUID> owners, Map<UUID, Map<UUID, UUID>> hubs) {

    /** Người được chỉ định đại diện phòng này ở gói này, null là trưởng phòng. */
    public UUID ownerOf(UUID bidId, UUID department) {
        var hub = hubs.get(bidId);
        return hub == null ? owners.get(department) : hub.get(department);
    }

    /** Có phải người đại diện của phòng này ở gói này. */
    public boolean represents(UUID bidId, UUID department) {
        var owner = ownerOf(bidId, department);
        return owner != null ? owner.equals(userId) : lead && department.equals(departmentId);
    }
}
