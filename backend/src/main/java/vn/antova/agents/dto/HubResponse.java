package vn.antova.agents.dto;

import java.util.List;
import java.util.UUID;

/** created sai là gói chưa tạo Hub, members khi đó là đội suy từ cấu hình mẫu. */
public record HubResponse(UUID bidId, boolean created, List<Member> members) {

    public record Member(AgentResponse agent, boolean inTeam) {}
}
