package vn.antova.agents.entity;

import java.util.UUID;

/** Bản chiếu để biết task nào chạy bằng số liệu cũ. */
public record RunFacts(UUID taskId, UUID bidId, int seq, int factsVersion) {}
