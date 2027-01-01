package vn.antova.aihub.dto;

import java.util.List;

/** Ca trượt AI nói câu trả lời dựa vào (used), đối chiếu với các ca đã gửi kèm đúng câu hỏi đó (sent). */
public record CasesUsed(List<String> used, List<String> sent) {

    /** Chỉ là căn cứ khi có ít nhất một ca và ca nào cũng nằm trong số đã gửi. */
    public boolean isGrounded() {
        return !used.isEmpty() && used.stream().allMatch(id -> id != null && sent.contains(id));
    }
}
