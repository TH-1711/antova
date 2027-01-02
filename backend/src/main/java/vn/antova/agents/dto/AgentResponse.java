package vn.antova.agents.dto;

import java.util.List;
import java.util.UUID;

/**
 * Một agent kèm phòng của nó. ownerUserId trống thì ownerName là trưởng phòng, cả hai trống khi phòng chưa có ai.
 * editable là người đang gọi được sửa agent này.
 */
public record AgentResponse(
        UUID departmentId,
        String departmentCode,
        String departmentName,
        boolean departmentActive,
        String name,
        String icon,
        String description,
        List<String> actions,
        List<String> dataScopes,
        List<String> tools,
        List<String> steps,
        String rules,
        UUID ownerUserId,
        String ownerName,
        boolean enabled,
        boolean editable) {}
