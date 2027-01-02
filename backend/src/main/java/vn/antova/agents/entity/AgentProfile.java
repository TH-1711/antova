package vn.antova.agents.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import java.util.List;
import java.util.UUID;

/**
 * Phần người dùng sửa được của một agent. steps chỉ chứa bước tùy chọn đang bật, hai bước khóa luôn chạy.
 * ownerUserId trống nghĩa là người phụ trách là trưởng phòng.
 */
@Embeddable
public record AgentProfile(
        String name,
        String icon,
        String description,
        @Convert(converter = StringListConverter.class) List<String> actions,
        @Column(name = "data_scopes") @Convert(converter = StringListConverter.class) List<String> dataScopes,
        @Convert(converter = StringListConverter.class) List<String> tools,
        @Convert(converter = StringListConverter.class) List<String> steps,
        String rules,
        UUID ownerUserId,
        boolean enabled) {

    public AgentProfile withOwner(UUID owner) {
        return new AgentProfile(name, icon, description, actions, dataScopes, tools, steps, rules, owner, enabled);
    }
}
