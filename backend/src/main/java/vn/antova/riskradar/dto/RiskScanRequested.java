package vn.antova.riskradar.dto;

import java.util.List;
import java.util.UUID;
import vn.antova.aihub.dto.BidContext;

/** Sự kiện service phát ra; job nhận sau khi transaction đã commit. */
public record RiskScanRequested(
        UUID scanId,
        UUID companyId,
        BidContext context,
        List<DraftText> drafts,
        List<LossCaseResponse> lossCases,
        boolean realAiAllowed) {}
