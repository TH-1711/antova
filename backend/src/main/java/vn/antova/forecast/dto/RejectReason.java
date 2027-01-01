package vn.antova.forecast.dto;

/** code là CATEGORY, PROVINCE, PRICE_LOW hoặc PRICE_HIGH; message là lời cho người dùng. */
public record RejectReason(String code, String message) {}
