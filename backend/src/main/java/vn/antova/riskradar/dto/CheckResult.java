package vn.antova.riskradar.dto;

/** Một dòng kết quả của core chấm, controller đổi sang dạng này để service và logic không biết tới AiClient. */
public record CheckResult(String id, String status, String severity, String reason) {}
