package vn.antova.agents.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.MemberResponse;
import vn.antova.account.service.MemberService;
import vn.antova.agents.dto.AgentRequest;
import vn.antova.agents.dto.AgentResponse;
import vn.antova.agents.entity.AgentProfile;
import vn.antova.agents.logic.AgentLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.DepartmentResponse;
import vn.antova.company.service.DepartmentService;

@Service
@Transactional
public class AgentService {

    private final AgentLogic agentLogic;
    private final DepartmentService departmentService;
    private final MemberService memberService;

    public AgentService(AgentLogic agentLogic, DepartmentService departmentService, MemberService memberService) {
        this.agentLogic = agentLogic;
        this.departmentService = departmentService;
        this.memberService = memberService;
    }

    @Transactional(readOnly = true)
    public List<AgentResponse> list(CurrentUser current) {
        var saved = agentLogic.saved(current.companyId());
        var members = memberService.list(current);
        var me = memberService.current(current);
        return departmentService.list(current).stream()
                .map(d -> toResponse(d,
                        agentLogic.profileOrDefault(saved, d.id(), d.code(), d.name()), members, me))
                .toList();
    }

    public AgentResponse update(CurrentUser current, UUID departmentId, AgentRequest request) {
        departmentService.get(current, departmentId);
        var me = memberService.current(current);
        if (!canEdit(me, departmentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Bạn chỉ sửa được agent của phòng mình.");
        }
        if (request.ownerUserId() != null) {
            memberService.get(current, request.ownerUserId());
        }
        agentLogic.save(current.companyId(), departmentId, toProfile(request));
        return list(current).stream().filter(a -> a.departmentId().equals(departmentId)).findFirst().orElseThrow();
    }

    private boolean canEdit(MemberResponse me, UUID departmentId) {
        return agentLogic.canEdit(me.admin(), me.lead(), me.departmentId(), departmentId);
    }

    private AgentResponse toResponse(DepartmentResponse d, AgentProfile p, List<MemberResponse> members,
            MemberResponse me) {
        var owner = members.stream()
                .filter(m -> p.ownerUserId() != null
                        ? m.id().equals(p.ownerUserId())
                        : m.lead() && d.id().equals(m.departmentId()))
                .findFirst().map(MemberResponse::fullName).orElse(null);
        return new AgentResponse(d.id(), d.code(), d.name(), d.active(), p.name(), p.icon(), p.description(),
                p.actions(), p.dataScopes(), p.tools(), p.steps(), p.rules(), p.ownerUserId(), owner, p.enabled(),
                canEdit(me, d.id()));
    }

    private static AgentProfile toProfile(AgentRequest r) {
        return new AgentProfile(r.name().strip(), r.icon(), r.description().strip(), r.actions(), r.dataScopes(),
                r.tools(), r.steps(), r.rules().strip(), r.ownerUserId(), r.enabled());
    }
}
