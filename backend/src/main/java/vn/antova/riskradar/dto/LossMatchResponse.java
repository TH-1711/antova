package vn.antova.riskradar.dto;

import java.util.List;
import java.util.UUID;

/** Ca trượt cũ liên quan tới các yêu cầu của một gói thầu. */
public record LossMatchResponse(LossCaseResponse lossCase, String matchedBy, List<UUID> requirementIds) {}
