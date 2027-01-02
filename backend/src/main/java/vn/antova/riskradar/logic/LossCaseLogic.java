package vn.antova.riskradar.logic;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.riskradar.dto.LossCaseCount;
import vn.antova.riskradar.dto.LossCaseRequest;
import vn.antova.riskradar.entity.LossCase;
import vn.antova.riskradar.repo.LossCaseRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class LossCaseLogic {

    /** Số ca tối đa gửi cho AI trong một lần quét hoặc một câu hỏi. */
    private static final int MAX_FOR_SCAN = 30;

    private final LossCaseRepo lossCaseRepo;

    public LossCaseLogic(LossCaseRepo lossCaseRepo) {
        this.lossCaseRepo = lossCaseRepo;
    }

    public Page<LossCase> list(UUID companyId, int page, int perPage) {
        return lossCaseRepo.findVisible(companyId, "", PageRequest.of(page - 1, perPage));
    }

    /** Ca cùng lĩnh vực được ưu tiên, rồi tới ca mới nhất. */
    public List<LossCase> relevant(UUID companyId, String category) {
        return lossCaseRepo.findVisible(companyId, category, PageRequest.of(0, MAX_FOR_SCAN)).getContent();
    }

    /** "Tương tự" là cùng lĩnh vực. Lĩnh vực chưa có ca thì không có dòng. */
    public List<LossCaseCount> countByCategory(UUID companyId) {
        return lossCaseRepo.countByCategory(companyId);
    }

    /** Ca riêng của công ty khác cũng báo không tìm thấy. */
    public LossCase visible(UUID companyId, UUID id) {
        return lossCaseRepo.findVisibleByIds(companyId, List.of(id)).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy ca trượt."));
    }

    public LossCase create(UUID companyId, LossCaseRequest r) {
        return lossCaseRepo.save(new LossCase(
                companyId, r.title().strip(), r.category().strip(), r.reason().strip(), r.lesson().strip(),
                Instant.now()));
    }

    /** Ca dùng chung cũng báo không tìm thấy, vì công ty không có quyền xóa. */
    public void delete(UUID companyId, UUID id) {
        lossCaseRepo.delete(lossCaseRepo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy ca trượt của công ty bạn.")));
    }
}
