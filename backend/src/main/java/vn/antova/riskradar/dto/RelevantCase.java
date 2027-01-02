package vn.antova.riskradar.dto;

import java.util.List;
import java.util.UUID;

/**
 * Ca trượt gửi sang ai-service, khớp LossCase và ReviewLossCase bên đó. matchedBy trống khi chưa so
 * với gói nào, tức là khi người hỏi muốn biết về mọi lần trượt. hasSource: có văn bản làm căn cứ.
 */
public record RelevantCase(
        UUID id, String title, String category, String reason, String lesson,
        String cause, String matchedBy, List<UUID> requirementIds, boolean hasSource) {

    public RelevantCase withLesson(String text) {
        return new RelevantCase(id, title, category, reason, text, cause, matchedBy, requirementIds, hasSource);
    }
}
