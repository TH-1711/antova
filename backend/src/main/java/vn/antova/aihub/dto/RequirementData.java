package vn.antova.aihub.dto;

/** Yêu cầu do job nhận từ AI, chưa kiểm tra. */
public record RequirementData(String name, String condition, int page, String quote, String severity) {}
