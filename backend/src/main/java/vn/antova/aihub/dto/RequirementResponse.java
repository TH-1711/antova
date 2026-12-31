package vn.antova.aihub.dto;

import java.util.UUID;

/** field là mã loại yêu cầu, null khi chưa phân loại. Các ô original là giá trị AI trích, có nghĩa khi edited. */
public record RequirementResponse(
        UUID id,
        String name,
        String condition,
        int page,
        String quote,
        String severity,
        String field,
        boolean confirmed,
        boolean edited,
        String originalName,
        String originalCondition,
        String originalField) {}
