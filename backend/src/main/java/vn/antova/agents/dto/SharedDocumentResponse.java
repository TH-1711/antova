package vn.antova.agents.dto;

import java.time.LocalDate;

/** Người ngoài phòng chỉ thấy tên, phiên bản và hạn của tài liệu được chia sẻ, không thấy nội dung. */
public record SharedDocumentResponse(String title, int version, LocalDate expiresOn) {}
