package vn.antova.agents.logic;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.agents.entity.DepartmentDocument;
import vn.antova.agents.entity.DocumentStatus;
import vn.antova.agents.repo.DepartmentDocumentRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class KnowledgeLogic {

    private final DepartmentDocumentRepo documentRepo;

    public KnowledgeLogic(DepartmentDocumentRepo documentRepo) {
        this.documentRepo = documentRepo;
    }

    public List<DepartmentDocument> list(UUID companyId, UUID departmentId) {
        return documentRepo.findByCompanyIdAndDepartmentIdOrderByTitleAscVersionDesc(companyId, departmentId);
    }

    public DepartmentDocument get(UUID id, UUID companyId) {
        return documentRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy tài liệu."));
    }

    /**
     * Bộ lọc duy nhất cho mọi thứ ra khỏi phòng: đã duyệt, đang bật chia sẻ và còn hiệu lực.
     * Người ngoài phòng chỉ được đi qua hàm này.
     */
    public List<DepartmentDocument> usable(UUID companyId, UUID departmentId, LocalDate today) {
        return list(companyId, departmentId).stream()
                .filter(d -> d.getStatus() == DocumentStatus.APPROVED && d.isShared())
                .filter(d -> d.getExpiresOn() == null || !d.getExpiresOn().isBefore(today))
                .toList();
    }

    public void share(DepartmentDocument document, boolean shared) {
        if (shared && document.getStatus() != DocumentStatus.APPROVED) {
            throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "Chỉ chia sẻ được bản đã duyệt.");
        }
        document.share(shared);
    }

    /** Cùng tên trong cùng phòng là phiên bản mới của tài liệu đó. */
    public DepartmentDocument add(
            UUID companyId, UUID departmentId, UUID createdBy, String title, String content, LocalDate expiresOn) {
        var version = list(companyId, departmentId).stream()
                .filter(d -> d.getTitle().equalsIgnoreCase(title))
                .mapToInt(DepartmentDocument::getVersion)
                .max().orElse(0) + 1;
        return documentRepo.save(new DepartmentDocument(
                companyId, departmentId, createdBy, title, version, content, expiresOn));
    }

    /** Duyệt bản này thì bản đã duyệt trước đó của cùng tài liệu ngừng dùng. */
    public void approve(UUID companyId, DepartmentDocument document, String approver) {
        if (document.getStatus() != DocumentStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "wrong_state", "Chỉ duyệt được bản chưa duyệt.");
        }
        list(companyId, document.getDepartmentId()).stream()
                .filter(d -> d.getStatus() == DocumentStatus.APPROVED && d.getTitle().equalsIgnoreCase(document.getTitle()))
                .forEach(DepartmentDocument::retire);
        document.approve(approver);
    }
}
