package vn.antova.aihub.dto;

import java.util.ArrayList;
import java.util.List;
import vn.antova.common.security.CurrentUser;

/**
 * aihub cần ca trượt nhưng không được gọi riskradar, vì riskradar đã gọi aihub. Sự kiện này được nghe đồng bộ:
 * riskradar điền vào trước khi lệnh phát sự kiện trả về. Ca trượt chỉ được chuyển tiếp cho AI, không đọc ở đây;
 * ID đi kèm để kiểm tra AI chỉ dẫn những ca đã gửi.
 */
public class LossCasesNeeded {

    private final CurrentUser user;
    private final String category;
    private final List<Object> cases = new ArrayList<>();

    private final List<String> caseIds = new ArrayList<>();

    public LossCasesNeeded(CurrentUser user, String category) {
        this.user = user;
        this.category = category;
    }

    public CurrentUser user() {
        return user;
    }

    public String category() {
        return category;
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
