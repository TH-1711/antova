package vn.antova.agents.dto;

import java.util.UUID;

/** File đã lưu kèm câu trả lời, và chữ đọc được từ nó. */
public record Attachment(UUID fileId, String text) {}
