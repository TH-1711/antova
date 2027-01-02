package vn.antova.agents.logic;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.AgentCatalog;
import vn.antova.agents.entity.AgentConfig;
import vn.antova.agents.entity.AgentDefaults;
import vn.antova.agents.entity.AgentProfile;
import vn.antova.agents.repo.AgentConfigRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AgentLogic {

    private final AgentConfigRepo agentRepo;

    public AgentLogic(AgentConfigRepo agentRepo) {
        this.agentRepo = agentRepo;
    }

    /** Cấu hình đã sửa của công ty, theo phòng. */
    public Map<UUID, AgentProfile> saved(UUID companyId) {
        return agentRepo.findByCompanyId(companyId).stream()
                .collect(Collectors.toMap(AgentConfig::getDepartmentId, config -> config.getProfile()));
    }


    public AgentProfile profileOrDefault(Map<UUID, AgentProfile> saved, UUID departmentId, String code, String name) {
        var profile = saved.get(departmentId);
        return profile != null ? profile : AgentDefaults.of(code, name);
    }

    /** Sửa agent: Bid Manager sửa mọi agent, trưởng phòng chỉ sửa agent phòng mình. */
    public boolean canEdit(boolean admin, boolean lead, UUID ownDepartment, UUID departmentId) {
        return admin || lead && departmentId.equals(ownDepartment);
    }

    /** Mọi lựa chọn của agent, ở thư viện mẫu hay ở Hub, phải nằm trong danh mục. */
    public void requireKnown(AgentProfile profile) {
        requireKnown(List.of(profile.icon()), AgentCatalog.ICONS);
        requireKnown(profile.actions(), AgentCatalog.ACTIONS);
        requireKnown(profile.dataScopes(), AgentCatalog.DATA_SCOPES);
        requireKnown(profile.tools(), AgentCatalog.TOOLS);
        requireKnown(profile.steps(), AgentCatalog.STEPS);
    }

    public void save(UUID companyId, UUID departmentId, AgentProfile profile) {
        requireKnown(profile);
        agentRepo.findByCompanyIdAndDepartmentId(companyId, departmentId).ifPresentOrElse(
                config -> config.update(profile),
                () -> agentRepo.save(new AgentConfig(companyId, departmentId, profile)));
    }

    private static void requireKnown(List<String> values, List<String> known) {
        if (!known.containsAll(values)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_option", "Có lựa chọn không nằm trong danh mục.");
        }
    }
}
