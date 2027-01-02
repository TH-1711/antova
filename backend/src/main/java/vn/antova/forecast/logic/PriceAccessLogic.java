package vn.antova.forecast.logic;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.forecast.entity.PriceViewer;
import vn.antova.forecast.repo.PriceViewerRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class PriceAccessLogic {

    private final PriceViewerRepo viewerRepo;

    public PriceAccessLogic(PriceViewerRepo viewerRepo) {
        this.viewerRepo = viewerRepo;
    }

    public List<UUID> viewers(UUID companyId, UUID bidId) {
        return viewerRepo.findByCompanyIdAndBidId(companyId, bidId).stream().map(PriceViewer::getUserId).toList();
    }

    /** Thay cả danh sách. Giữ dòng cũ còn trong danh sách, để không vướng ràng buộc trùng. */
    public void replace(UUID companyId, UUID bidId, Collection<UUID> userIds) {
        var wanted = userIds.stream().collect(Collectors.toSet());
        for (var row : viewerRepo.findByCompanyIdAndBidId(companyId, bidId)) {
            if (!wanted.remove(row.getUserId())) {
                viewerRepo.delete(row);
            }
        }
        wanted.forEach(id -> viewerRepo.save(new PriceViewer(companyId, bidId, id)));
    }
}
