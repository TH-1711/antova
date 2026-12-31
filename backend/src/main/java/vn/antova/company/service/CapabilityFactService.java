package vn.antova.company.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.company.dto.CapabilityFactRequest;
import vn.antova.company.dto.CapabilityFactResponse;
import vn.antova.company.dto.CapabilityFileResponse;
import vn.antova.company.entity.Capability;
import vn.antova.company.entity.CapabilityEvidence;
import vn.antova.company.logic.CapabilityFactLogic;
import vn.antova.company.logic.CapabilityFileLogic;

@Service
@Transactional
public class CapabilityFactService {

    private final CapabilityFactLogic factLogic;
    private final CapabilityFileLogic fileLogic;

    public CapabilityFactService(CapabilityFactLogic factLogic, CapabilityFileLogic fileLogic) {
        this.factLogic = factLogic;
        this.fileLogic = fileLogic;
    }

    @Transactional(readOnly = true)
    public List<CapabilityFactResponse> list(CurrentUser user) {
        return toResponses(user.companyId(), factLogic.list(user.companyId()));
    }

    public CapabilityFactResponse create(CurrentUser user, CapabilityFactRequest request) {
        return toResponse(user.companyId(), factLogic.create(user.companyId(), request));
    }

    public CapabilityFactResponse replace(CurrentUser user, UUID id, CapabilityFactRequest request) {
        return toResponse(user.companyId(), factLogic.replace(user.companyId(), id, request));
    }

    public CapabilityFactResponse confirm(CurrentUser user, UUID id) {
        return toResponse(user.companyId(), factLogic.confirm(user, id));
    }

    private CapabilityFactResponse toResponse(UUID companyId, Capability fact) {
        return toResponses(companyId, List.of(fact)).getFirst();
    }

    /** Minh chứng và tên file nạp một lần cho cả danh sách. */
    private List<CapabilityFactResponse> toResponses(UUID companyId, List<Capability> facts) {
        var evidence = factLogic.evidenceOf(companyId, facts.stream().map(Capability::getId).toList());
        var names = fileLogic.list(companyId).stream()
                .collect(Collectors.toMap(CapabilityFileResponse::id, CapabilityFileResponse::fileName));
        var byFact = evidence.stream().collect(Collectors.groupingBy(CapabilityEvidence::getCapabilityId));
        return facts.stream()
                .map(f -> toResponse(f, toEvidence(byFact.getOrDefault(f.getId(), List.of()), names)))
                .toList();
    }

    private static List<CapabilityFactResponse.Evidence> toEvidence(
            List<CapabilityEvidence> items, Map<UUID, String> names) {
        return items.stream()
                .map(e -> new CapabilityFactResponse.Evidence(e.getFileId(), names.get(e.getFileId()), e.getPage()))
                .sorted(Comparator.comparing(CapabilityFactResponse.Evidence::file)
                        .thenComparing(CapabilityFactResponse.Evidence::fileId)
                        .thenComparingInt(CapabilityFactResponse.Evidence::page))
                .toList();
    }

    private static CapabilityFactResponse toResponse(Capability c, List<CapabilityFactResponse.Evidence> evidence) {
        return new CapabilityFactResponse(
                c.getId(), c.getKind().name(), c.getName(), c.getDetail(), c.getField(), c.getAmount(),
                c.getUnit(), c.getExpiresOn(), evidence, c.getMissingDocs(),
                c.getConfirmedAt() != null, c.getConfirmedAt());
    }
}
