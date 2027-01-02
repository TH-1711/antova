package vn.antova.forecast.dto;

import jakarta.validation.constraints.Size;

/** Lý do được để trống, để việc bỏ gói không bị chặn vì chưa nghĩ ra câu chữ. */
public record DeclineRequest(@Size(max = 1000, message = "Lý do tối đa 1000 ký tự.") String reason) {}
