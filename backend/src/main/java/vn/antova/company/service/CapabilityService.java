package vn.antova.company.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.dto.CapabilityRequest;
import vn.antova.company.dto.CapabilityResponse;
import vn.antova.company.entity.Capability;
import vn.antova.company.logic.CapabilityLogic;

@Service
@Transactional
public class CapabilityService {

    private final CapabilityLogic capabilityLogic;

    public CapabilityService(CapabilityLogic capabilityLogic) {
        this.capabilityLogic = capabilityLogic;
    }

    @Transactional(readOnly = true)
    public List<CapabilityResponse> listAll(CurrentUser user) {
        return capabilityLogic.listAll(user.companyId()).stream().map(CapabilityService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CapabilityResponse> list(CurrentUser user, String kind) {
        return capabilityLogic.list(user.companyId(), kind).stream().map(CapabilityService::toResponse).toList();
    }

    public CapabilityResponse create(CurrentUser user, String kind, CapabilityRequest request) {
        return toResponse(capabilityLogic.create(user.companyId(), kind, request));
    }

    public CapabilityResponse update(CurrentUser user, UUID id, CapabilityRequest request) {
        return toResponse(capabilityLogic.update(user.companyId(), id, request));
    }

    public void delete(CurrentUser user, UUID id) {
        capabilityLogic.delete(user.companyId(), id);
    }

    private static CapabilityResponse toResponse(Capability c) {
        return new CapabilityResponse(
                c.getId(), c.getKind().name(), c.getName(), c.getDetail(), c.getAmount(), c.getExpiresOn());
    }
}
