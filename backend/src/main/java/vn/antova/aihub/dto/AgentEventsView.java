package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Nhật ký một lượt agent do ai-service trả, khớp RunEvents trong ai-service/app/model/event.py, và được đưa
 * nguyên cho frontend để vẽ dòng thời gian. next là số thứ tự để hỏi tiếp lần sau.
 */
public record AgentEventsView(List<Event> events, long next) {

    public AgentEventsView {
        events = events == null ? List.of() : events;
    }

    /** text là câu mô tả cho người dùng. data là tên, số và mã, không có bản nháp hay nội dung HSMT. */
    public record Event(long seq, Instant at, String actor, String kind, String text, Map<String, Object> data) {}
}
