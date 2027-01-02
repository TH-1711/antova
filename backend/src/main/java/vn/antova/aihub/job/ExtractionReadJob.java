package vn.antova.aihub.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.antova.aihub.dto.DocumentChange;
import vn.antova.aihub.dto.ExtractionOutcome;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.dto.PreviousReading;
import vn.antova.aihub.dto.RequirementData;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.DiffResult;
import vn.antova.common.ai.AiClient.ExtractResult;

/** Hỏi AI: đọc cả HSMT, hoặc chỉ các mục đã đổi so với lần trích trước. Chỉ job gọi, ngoài transaction. */
@Component
class ExtractionReadJob {

    /** Câu trong needsReview không có điều kiện và mức độ, nên ghi như câu còn nghi ngờ. */
    private static final String REREAD = "Cần đọc lại trang gốc.";
    private static final String UNCLEAR = "Cần làm rõ";

    private final AiClient aiClient;

    ExtractionReadJob(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    ExtractionOutcome read(ExtractionRequested event) {
        return event.previous() == null ? readAll(event) : readChanges(event, event.previous());
    }

    private ExtractionOutcome readAll(ExtractionRequested event) {
        var result = aiClient.extractRequirements(event.tenderCode(), event.pages());
        return ExtractionOutcome.full(result.mode(), itemsOf(result));
    }

    private ExtractionOutcome readChanges(ExtractionRequested event, PreviousReading previous) {
        var diff = aiClient.diffDocument(previous.pages(), event.pages(), previous.quotes());
        var changes = diff.changes().stream()
                .map(c -> new DocumentChange(c.label(), c.page(), c.status()))
                .toList();
        if (diff.changedPages().isEmpty()) {
            return new ExtractionOutcome(previous.mode(), List.of(), kept(previous, diff), changes);
        }
        var result = aiClient.extractChanged(event.tenderCode(), diff.changedPages());
        // Đổi chế độ AI giữa hai lần thì không trộn: kết quả mẫu không được nằm chung với kết quả thật.
        return result.mode() == previous.mode()
                ? new ExtractionOutcome(result.mode(), itemsOf(result), kept(previous, diff), changes)
                : readAll(event);
    }

    private static Map<UUID, Integer> kept(PreviousReading previous, DiffResult diff) {
        var kept = new HashMap<UUID, Integer>();
        IntStream.range(0, previous.requirementIds().size())
                .filter(i -> diff.keptPages().get(i) != null)
                .forEach(i -> kept.put(previous.requirementIds().get(i), diff.keptPages().get(i)));
        return kept;
    }

    /** Câu trong needsReview cũng được lưu, để người dùng thấy và sửa thay vì mất hẳn. */
    private static List<RequirementData> itemsOf(ExtractResult result) {
        var checked = result.requirements().stream()
                .map(r -> new RequirementData(r.name(), r.condition(), r.page(), r.quote(), r.severity(),
                        r.metric(), r.op(), r.value(), r.unit(), r.group(),
                        !Boolean.FALSE.equals(r.guardPassed()), r.guardReason()));
        var unproven = result.needsReview().stream()
                .map(u -> new RequirementData(u.name(), REREAD, u.page(), u.quote(), UNCLEAR,
                        null, null, null, null, null, false, u.reason()));
        return Stream.concat(checked, unproven).toList();
    }
}
