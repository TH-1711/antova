package vn.antova.agents.logic;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.AgentProfile;
import vn.antova.agents.entity.BidAgent;
import vn.antova.agents.entity.BidOwner;
import vn.antova.agents.repo.BidAgentRepo;
import vn.antova.common.web.ApiException;

/** Đội agent của từng gói. Gói không có dòng nào là chưa tạo Hub, khi đó dùng cấu hình mẫu của công ty. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class HubLogic {

    private final BidAgentRepo bidAgentRepo;

    public HubLogic(BidAgentRepo bidAgentRepo) {
        this.bidAgentRepo = bidAgentRepo;
    }

    /** Cả những phòng đã ra khỏi đội. */
    public List<BidAgent> team(UUID companyId, UUID bidId) {
        return bidAgentRepo.findByCompanyIdAndBidId(companyId, bidId);
    }

    public List<BidOwner> owners(UUID companyId) {
        return bidAgentRepo.findOwners(companyId);
    }

    public BidAgent add(UUID companyId, UUID bidId, UUID departmentId, AgentProfile profile) {
        return bidAgentRepo.save(new BidAgent(companyId, bidId, departmentId, profile));
    }

    /** Gói chưa có Hub thì phòng nào cũng nhận được task. */
    public boolean inTeam(List<BidAgent> team, UUID departmentId) {
        return team.isEmpty() || team.stream()
                .anyMatch(a -> a.isInTeam() && a.getDepartmentId().equals(departmentId));
    }

    public void requireInTeam(UUID companyId, UUID bidId, UUID departmentId) {
        if (!inTeam(team(companyId, bidId), departmentId)) {
            throw new ApiException(HttpStatus.CONFLICT, "not_in_team", "Phòng này không còn trong đội của gói.");
        }
    }
}
