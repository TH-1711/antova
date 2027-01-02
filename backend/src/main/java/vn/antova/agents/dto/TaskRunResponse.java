package vn.antova.agents.dto;

import java.time.Instant;

public record TaskRunResponse(
        int seq, boolean byAi, String author, int factsVersion, String result, String aiMode, Instant createdAt) {}
