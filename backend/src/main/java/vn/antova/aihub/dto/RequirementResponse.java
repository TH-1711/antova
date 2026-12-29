package vn.antova.aihub.dto;

import java.util.UUID;

public record RequirementResponse(
        UUID id, String name, String condition, int page, String quote, String severity) {}
