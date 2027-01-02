package vn.antova.agents.dto;

import jakarta.validation.constraints.NotNull;

/** Công tắc "cho phép dùng khi tư vấn". */
public record ShareRequest(@NotNull(message = "Chọn bật hoặc tắt.") Boolean shared) {}
