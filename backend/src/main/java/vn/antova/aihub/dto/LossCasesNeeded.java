package vn.antova.aihub.dto;

import java.util.ArrayList;
import java.util.List;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.TenderResponse;

/**
 * aihub cần ca trượt nhưng không được gọi riskradar, vì riskradar đã gọi aihub. Sự kiện này được nghe đồng bộ:
 * riskradar điền vào trước khi lệnh phát sự kiện trả về. Ca trượt chỉ được chuyển tiếp cho AI, không đọc ở đây;
 * ID đi kèm để kiểm tra AI chỉ dẫn những ca đã gửi.
 */
public class LossCasesNeeded {

    private final CurrentUser user;
    private final TenderResponse tender;
    private final List<RequirementResponse> requirements;
    private final boolean everyCase;
    private final List<Object> cases = new ArrayList<>();

    private final List<String> caseIds = new ArrayList<>();

    private LossCasesNeeded(
            CurrentUser user, TenderResponse tender, List<RequirementResponse> requirements, boolean everyCase) {
        this.user = user;
        this.tender = tender;
        this.requirements = requirements;
        this.everyCase = everyCase;
    }

    /** Để soạn: chỉ ca liên quan tới các yêu cầu này. */
    public static LossCasesNeeded toWrite(
            CurrentUser user, TenderResponse tender, List<RequirementResponse> requirements) {
        return new LossCasesNeeded(user, tender, requirements, false);
    }

    /** Để trả lời câu hỏi: người dùng có thể hỏi về mọi lần trượt, kể cả thua giá. */
    public static LossCasesNeeded toAnswer(CurrentUser user, TenderResponse tender) {
        return new LossCasesNeeded(user, tender, List.of(), true);
    }

    public CurrentUser user() {
        return user;
    }

    public TenderResponse tender() {
        return tender;
    }

    public List<RequirementResponse> requirements() {
        return requirements;
    }

    public boolean everyCase() {
        return everyCase;
    }

    public void provide(List<?> found, List<String> ids) {
        cases.addAll(found);
        caseIds.addAll(ids);
    }

    public List<Object> cases() {
        return List.copyOf(cases);
    }

    public List<String> caseIds() {
        return List.copyOf(caseIds);
    }
}
