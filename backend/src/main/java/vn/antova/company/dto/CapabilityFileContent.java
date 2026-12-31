package vn.antova.company.dto;

/** Nội dung một file để tải về. */
public record CapabilityFileContent(String fileName, String contentType, byte[] content) {}
