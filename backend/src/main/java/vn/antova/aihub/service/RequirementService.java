package vn.antova.aihub.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.RequirementReviewRequest;
import vn.antova.aihub.entity.Requirement;
import vn.antova.aihub.logic.RequirementLogic;
import vn.antova.common.security.CurrentUser;

@Service
@Transactional
public class RequirementService {

    private final RequirementLogic requirementLogic;

    public RequirementService(RequirementLogic requirementLogic) {
        this.requirementLogic = requirementLogic;
    }

    public RequirementResponse review(CurrentUser user, UUID id, RequirementReviewRequest request) {
        return toResponse(requirementLogic.review(user.companyId(), id, request));
    }

    static RequirementResponse toResponse(Requirement r) {
        return new RequirementResponse(
                r.getId(), r.getName(), r.getCondition(), r.getPageNumber(), r.getQuote(), r.getSeverity(),
                r.isConfirmed(), r.isEdited(), r.getOriginalName(), r.getOriginalCondition(),
                r.getRequirementGroup(), r.getMetric(), r.isGuardPassed(), r.getGuardReason());
    }
}
