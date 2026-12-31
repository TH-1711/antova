package vn.antova.aihub.logic;

import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementReviewRequest;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.entity.RequirementField;
import vn.antova.aihub.repo.RequirementRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class RequirementLogic {

    private final RequirementRepo requirementRepo;

    public RequirementLogic(RequirementRepo requirementRepo) {
        this.requirementRepo = requirementRepo;
    }

    /** Của công ty khác thì báo không tìm thấy, để không lộ là bản ghi có tồn tại. */
    public Requirement review(UUID companyId, UUID id, RequirementReviewRequest request) {
        var requirement = requirementRepo.findOwnedForUpdate(id, companyId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy yêu cầu."));
        var field = request.field() == null
                ? requirement.getField()
                : RequirementField.find(request.field()).orElse(null);
        requirement.review(request.name(), request.condition(), field, request.confirms());
        return requirement;
    }
}
