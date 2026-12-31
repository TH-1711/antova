package vn.antova.aihub.dto;

/** Yêu cầu do job nhận từ AI, chưa kiểm tra. field là mã loại yêu cầu, null khi AI không phân loại được. */
public record RequirementData(
        String name, String condition, int page, String quote, String severity, String field) {}
