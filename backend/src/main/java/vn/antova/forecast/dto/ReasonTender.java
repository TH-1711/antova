package vn.antova.forecast.dto;

/** Phần công khai của gói gửi kèm câu lý do, để AI hiểu "ở đây", "bên này" là gì. */
public record ReasonTender(String name, String investor, String category, String province) {}
