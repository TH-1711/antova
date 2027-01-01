package vn.antova.riskradar.dto;

/** Cảnh báo do job nhận từ AI, chưa kiểm tra. */
public record WarningData(
        String title, String detail, String severity, String lossCaseId, int page, String quote,
        String explanation) {}
