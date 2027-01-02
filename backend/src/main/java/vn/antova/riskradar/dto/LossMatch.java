package vn.antova.riskradar.dto;

import java.util.List;
import java.util.UUID;
import vn.antova.riskradar.entity.LossCase;

/** Một ca trượt so với gói đang xét. requirementIds là yêu cầu của gói đang xét, rỗng khi chỉ so được bằng chữ. */
public record LossMatch(LossCase lossCase, MatchedBy by, List<UUID> requirementIds) {

    /** Các ca cùng kind là về cùng một chỉ số, hoặc cùng một nhóm yêu cầu. */
    public String kind() {
        var lost = lossCase.getRequirement();
        return by + switch (by) {
            case METRIC -> lost.metric();
            case GROUP -> lost.group();
            case TEXT -> "";
        };
    }
}
