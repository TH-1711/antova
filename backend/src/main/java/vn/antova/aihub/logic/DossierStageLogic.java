package vn.antova.aihub.logic;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.entity.DossierStage;

/** Giai đoạn suy ra từ việc đã làm thật, không lưu riêng nên không lệch với dữ liệu. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DossierStageLogic {

    public DossierStage stageOf(boolean locked, boolean drafting, boolean scored, boolean hasRequirements, boolean allDrafted) {
        if (locked) {
            return DossierStage.LOCKED;
        }
        if (drafting && allDrafted) {
            return DossierStage.AWAITING_APPROVAL;
        }
        if (drafting) {
            return scored ? DossierStage.CHECKING : DossierStage.DRAFTING;
        }
        return hasRequirements ? DossierStage.EVALUATING : DossierStage.DISCOVERED;
    }
}
