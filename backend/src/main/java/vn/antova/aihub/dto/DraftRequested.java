package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;

/** Sự kiện service phát ra; job nhận sau khi transaction đã commit. */
public record DraftRequested(UUID draftId, String kind, BidContext context, List<Object> lossCases) {}
