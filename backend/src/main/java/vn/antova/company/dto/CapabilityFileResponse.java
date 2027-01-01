package vn.antova.company.dto;

import java.time.Instant;
import java.util.UUID;

public record CapabilityFileResponse(
        UUID id, String fileName, String contentType, long sizeBytes, Instant uploadedAt) {}
