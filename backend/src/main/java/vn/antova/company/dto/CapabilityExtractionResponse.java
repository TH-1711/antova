package vn.antova.company.dto;

import java.math.BigDecimal;
import java.util.List;
import vn.antova.common.persistence.AiMode;

/** Chỉ số đề xuất từ một file. Chưa lưu gì: người dùng duyệt từng mục rồi mới tạo chỉ số. */
public record CapabilityExtractionResponse(
        AiMode aiMode, List<Proposal> facts, int dropped, List<Integer> unreadPages) {

    /** scanned đúng khi trang đọc bằng nhận dạng chữ, con số cần được nhìn lại. */
    public record Proposal(
            String field, String name, BigDecimal value, String unit, int page, String quote, boolean scanned) {}
}
