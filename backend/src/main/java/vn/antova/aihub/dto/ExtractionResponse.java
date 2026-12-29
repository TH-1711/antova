package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ExtractionResponse(
        UUID id, UUID tenderId, String status, Instant createdAt, List<RequirementResponse> requirements) {}
