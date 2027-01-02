package vn.antova.agents.dto;

import java.util.UUID;
import vn.antova.common.security.CurrentUser;

/** Task vừa vào hàng chờ chạy: mới gửi, bị yêu cầu sửa, hoặc đã có câu trả lời. */
public record TaskQueued(CurrentUser user, UUID taskId) {}
