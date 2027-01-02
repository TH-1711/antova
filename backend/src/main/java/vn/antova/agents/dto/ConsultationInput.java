package vn.antova.agents.dto;

import java.util.List;

/** Gửi sang /v1/consultations. documents chỉ gồm thứ người hỏi được nghe. */
public record ConsultationInput(String department, String question, List<Document> documents) {
    public record Document(String id, String title, String text) {}
}
