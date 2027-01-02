package vn.antova.agents.dto;

import java.util.Map;

/** Phần đã lọc của một câu hỏi, giữ giữa hai transaction trong lúc gọi AI. */
public record ConsultationDraft(ConsultationInput input, Map<String, Source> sources, String noAnswer) {
    public record Source(String title, Integer version, java.time.LocalDate expiresOn) {}
}
