package vn.antova.aihub.dto;

import java.util.UUID;

/** Sự kiện service phát ra; job nhận sau khi transaction đã commit. */
public record DraftRequested(UUID draftId, String kind, BidContext context, boolean realAiAllowed) {}
