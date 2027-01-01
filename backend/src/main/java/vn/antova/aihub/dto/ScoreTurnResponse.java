package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.UUID;

public record ScoreTurnResponse(
        UUID id,
        UUID bidId,
        String message,
        String status,
        String aiMode,
        String failureReason,
        String reply,
        ScoreTurnProposal proposal,
        ScoreTurnAsked asked,
        Instant createdAt) {}
