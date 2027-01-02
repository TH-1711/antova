package vn.antova.forecast.dto;

import java.time.Instant;
import java.util.UUID;

/** choice: GO, NO_GO hoặc UNDO. reason là null khi người dùng không ghi. */
public record TenderDecisionResponse(UUID id, UUID tenderId, String choice, String reason, Instant createdAt) {}
