package vn.antova.riskradar.dto;

/** Số ca trượt một công ty thấy được trong một lĩnh vực. */
public record LossCaseCount(String category, long count) {}
