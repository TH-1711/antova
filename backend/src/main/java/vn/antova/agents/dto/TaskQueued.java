package vn.antova.agents.dto;

import java.util.UUID;

/** Task vừa vào hàng chờ chạy: mới gửi, bị yêu cầu sửa, hoặc đã có câu trả lời. */
public record TaskQueued(UUID companyId, UUID taskId) {}
