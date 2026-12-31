package vn.antova.forecast.dto;

/** Nội dung một file để tải về. */
public record BidFileContent(String fileName, String contentType, byte[] content) {}
