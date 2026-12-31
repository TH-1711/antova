package vn.antova.company.logic;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityFactRequest;
import vn.antova.company.entity.Capability;
import vn.antova.company.entity.CapabilityEvidence;
import vn.antova.company.repo.CapabilityEvidenceRepo;
import vn.antova.company.repo.CapabilityRepo;

/** Chỉ số là mục năng lực có field, kèm minh chứng và xác nhận của người dùng. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class CapabilityFactLogic {

    private final CapabilityLogic capabilityLogic;
    private final CapabilityFileLogic fileLogic;
    private final CapabilityRepo capabilityRepo;
    private final CapabilityEvidenceRepo evidenceRepo;

    public CapabilityFactLogic(
            CapabilityLogic capabilityLogic,
            CapabilityFileLogic fileLogic,
            CapabilityRepo capabilityRepo,
            CapabilityEvidenceRepo evidenceRepo) {
        this.capabilityLogic = capabilityLogic;
        this.fileLogic = fileLogic;
        this.capabilityRepo = capabilityRepo;
        this.evidenceRepo = evidenceRepo;
    }

    public List<Capability> list(UUID companyId) {
        return capabilityRepo.findByCompanyIdAndFieldNotNullOrderByKindAscNameAscIdAsc(companyId);
    }

    public List<CapabilityEvidence> evidenceOf(UUID companyId, Collection<UUID> capabilityIds) {
        return evidenceRepo.findByCompanyIdAndCapabilityIdIn(companyId, capabilityIds);
    }

    public Capability create(UUID companyId, CapabilityFactRequest request) {
        var capability = capabilityLogic.newItem(companyId, CapabilityLogic.parseKind(request.kind()));
        fill(capability, request);
        var saved = capabilityRepo.save(capability);
        attach(companyId, saved.getId(), request);
        return saved;
    }

    /** Cũng dùng để gắn chỉ số vào một mục cũ chưa có field. */
    public Capability replace(UUID companyId, UUID id, CapabilityFactRequest request) {
        var kind = CapabilityLogic.parseKind(request.kind());
        var capability = capabilityLogic.get(companyId, id);
        if (capability.getKind() != kind) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "kind_mismatch", "Không đổi được nhóm của mục này.");
        }
        fill(capability, request);
        evidenceRepo.deleteOfCapability(companyId, id);
        attach(companyId, id, request);
        return capability;
    }

    public Capability confirm(CurrentUser user, UUID id) {
        var capability = capabilityLogic.get(user.companyId(), id);
        if (capability.getField() == null) {
            throw ApiException.notFound("Không tìm thấy chỉ số.");
        }
        if (capability.getAmount() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "value_required", "Nhập giá trị rồi mới xác nhận được.");
        }
        if (!evidenceRepo.existsByCompanyIdAndCapabilityId(user.companyId(), id)) {
            throw new ApiException(HttpStatus.CONFLICT, "evidence_required",
                    "Gắn ít nhất một minh chứng rồi mới xác nhận được.");
        }
        capability.confirm(user.userId(), Instant.now().truncatedTo(ChronoUnit.MICROS));
        return capability;
    }

    private static void fill(Capability capability, CapabilityFactRequest r) {
        var detail = r.detail() == null ? "" : r.detail().strip();
        var unit = r.unit() == null || r.unit().isBlank() ? null : r.unit().strip();
        var missingDocs = r.missingDocs() == null ? List.<String>of() : r.missingDocs();
        capability.describe(r.name().strip(), detail, r.value(), r.expiresOn());
        capability.measure(r.field(), unit, missingDocs);
    }

    /** Hai minh chứng cùng file cùng trang gộp làm một. */
    private void attach(UUID companyId, UUID capabilityId, CapabilityFactRequest request) {
        if (request.evidence() == null) {
            return;
        }
        var items = request.evidence().stream()
                .map(e -> new CapabilityFactRequest.Evidence(e.fileId(), e.page() == null ? 1 : e.page()))
                .distinct()
                .toList();
        var fileIds = items.stream().map(CapabilityFactRequest.Evidence::fileId).collect(Collectors.toSet());
        fileLogic.requireOwned(companyId, fileIds);
        evidenceRepo.saveAll(items.stream()
                .map(e -> new CapabilityEvidence(companyId, capabilityId, e.fileId(), e.page()))
                .toList());
    }
}
