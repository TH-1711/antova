package vn.antova.aihub.dto;

/** Yêu cầu agent đang hỏi trong câu trả lời, để giao diện tô sáng đúng dòng. */
public record ScoreTurnAsked(String requirementId, String field) {}
