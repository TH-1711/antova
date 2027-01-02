package vn.antova.forecast.dto;

import java.time.Instant;
import java.util.UUID;

public record BidFileResponse(UUID id, String fileName, String contentType, long sizeBytes, Instant uploadedAt, UUID dossierItemId, boolean price) {}
