package vn.antova.aihub.logic;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.DossierFrame;
import vn.antova.aihub.entity.DossierItem;
import vn.antova.aihub.entity.DossierItemKind;
import vn.antova.aihub.repo.DossierItemRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DossierItemLogic {

    private final DossierItemRepo itemRepo;

    public DossierItemLogic(DossierItemRepo itemRepo) {
        this.itemRepo = itemRepo;
    }

    /** Cả mục đã bỏ. Rỗng là gói không dùng danh mục. */
    public List<DossierItem> list(UUID companyId, UUID bidId) {
        return itemRepo.findByCompanyIdAndBidIdOrderByPosition(companyId, bidId);
    }

    public DossierItem get(UUID companyId, UUID bidId, UUID id) {
        return itemRepo.findByIdAndCompanyIdAndBidId(id, companyId, bidId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy mục hồ sơ."));
    }

    public DossierItem add(UUID companyId, UUID bidId, String name, DossierItemKind kind) {
        var position = list(companyId, bidId).stream().mapToInt(DossierItem::getPosition).max().orElse(0) + 1;
        return itemRepo.save(new DossierItem(companyId, bidId, position, name, kind));
    }

    /** Mục theo nhu cầu chỉ bắt buộc khi HSMT có yêu cầu thuộc phòng đó. */
    public void createFrame(UUID companyId, UUID bidId, Set<String> departmentsWithRequirements) {
        for (var frame : DossierFrame.ALL) {
            var item = new DossierItem(companyId, bidId, frame.position(), frame.title(), frame.kind());
            var required = frame.always() || departmentsWithRequirements.contains(frame.departmentCode());
            item.assign(frame.draftKind(), frame.departmentCode(), required);
            itemRepo.save(item);
        }
    }
}
