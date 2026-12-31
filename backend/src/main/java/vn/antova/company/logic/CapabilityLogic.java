package vn.antova.company.logic;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityRequest;
import vn.antova.company.entity.Capability;
import vn.antova.company.entity.CapabilityKind;
import vn.antova.company.repo.CapabilityRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class CapabilityLogic {

    /** Mọi mục đều được gửi cho AI khi soạn hồ sơ, nên phải có giới hạn. */
    private static final int MAX_PER_KIND = 100;

    private final CapabilityRepo capabilityRepo;

    public CapabilityLogic(CapabilityRepo capabilityRepo) {
        this.capabilityRepo = capabilityRepo;
    }

    public List<Capability> listAll(UUID companyId) {
        return capabilityRepo.findByCompanyIdOrderByKindAscNameAscIdAsc(companyId);
    }

    public List<Capability> list(UUID companyId, String kind) {
        return capabilityRepo.findByCompanyIdAndKindOrderByNameAscIdAsc(companyId, parseKind(kind));
    }

    public Capability create(UUID companyId, String kindName, CapabilityRequest request) {
        var capability = newItem(companyId, parseKind(kindName));
        describe(capability, request);
        return capabilityRepo.save(capability);
    }

    /** Mục mới chưa lưu. Chỉ số và mục thường dùng chung giới hạn của nhóm. */
    Capability newItem(UUID companyId, CapabilityKind kind) {
        if (capabilityRepo.countByCompanyIdAndKind(companyId, kind) >= MAX_PER_KIND) {
            throw new ApiException(HttpStatus.CONFLICT, "capability_limit",
                    "Mỗi nhóm năng lực có tối đa 100 mục. Xóa bớt mục cũ rồi thêm lại.");
        }
        return new Capability(companyId, kind);
    }

    public Capability update(UUID companyId, UUID id, CapabilityRequest request) {
        var capability = get(companyId, id);
        describe(capability, request);
        return capability;
    }

    public void delete(UUID companyId, UUID id) {
        capabilityRepo.delete(get(companyId, id));
    }

    Capability get(UUID companyId, UUID id) {
        return capabilityRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy mục năng lực."));
    }

    private static void describe(Capability capability, CapabilityRequest r) {
        var detail = r.detail() == null ? "" : r.detail().strip();
        capability.describe(r.name().strip(), detail, r.amount(), r.expiresOn());
    }

    static CapabilityKind parseKind(String kind) {
        try {
            return CapabilityKind.valueOf(kind);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_kind", "Nhóm năng lực không hợp lệ.");
        }
    }
}
