package vn.antova.agents.entity;

import java.util.List;
import java.util.Map;

/** Cấu hình agent của 8 phòng có sẵn. Phòng do quản trị tự thêm dùng cấu hình chung. */
public final class AgentDefaults {

    private record Preset(String icon, String description, List<String> actions, List<String> tools) {}

    private static final Preset OTHER = new Preset("bot", "Chuẩn bị phần việc của phòng cho hồ sơ dự thầu.",
            List.of(), List.of("SEARCH_CAPABILITY", "ASK_DOCUMENT"));

    private static final Map<String, Preset> PRESETS = Map.of(
            "LEGAL", new Preset("shield", "Hồ sơ pháp lý, tính hợp lệ, bảo đảm dự thầu và giấy phép.",
                    List.of("A02"), List.of("SEARCH_CAPABILITY", "CHECK_EXPIRY", "ASK_DOCUMENT")),
            "FINANCE", new Preset("money", "Năng lực tài chính: báo cáo tài chính, doanh thu, thuế, cam kết tín dụng.",
                    List.of("A03"), List.of("SEARCH_CAPABILITY", "CHECK_EXPIRY", "ASK_DOCUMENT")),
            "SALES", new Preset("award", "Kinh nghiệm và hợp đồng tương tự đã thực hiện.",
                    List.of("A04"), List.of("RANK_CONTRACTS", "FIND_LOSS_CASES", "ASK_DOCUMENT")),
            "PURCHASING", new Preset("truck", "Tài liệu của hãng: ủy quyền bán hàng, CO/CQ, cam kết cung cấp.",
                    List.of("A07"), List.of("SEARCH_CAPABILITY", "CHECK_EXPIRY", "ASK_DOCUMENT")),
            "HR", new Preset("users", "Nhân sự chủ chốt: bằng cấp, chứng chỉ, kinh nghiệm.",
                    List.of("A05"), List.of("SEARCH_CAPABILITY", "CHECK_EXPIRY", "ASK_DOCUMENT")),
            "WAREHOUSE", new Preset("wrench", "Thiết bị huy động cho gói thầu: sẵn có, kiểm định, đi thuê.",
                    List.of("A06"), List.of("SEARCH_CAPABILITY", "CHECK_EXPIRY", "ASK_DOCUMENT")),
            "TECHNICAL", new Preset("pen", "Đề xuất kỹ thuật và giải pháp.",
                    List.of("A08"), List.of("SEARCH_CAPABILITY", "ASK_DOCUMENT")),
            "PROJECT", new Preset("calendar", "Tiến độ thực hiện và kế hoạch triển khai.",
                    List.of("A09"), List.of("FIND_LOSS_CASES", "ASK_DOCUMENT")));

    public static AgentProfile of(String departmentCode, String departmentName) {
        var preset = PRESETS.getOrDefault(departmentCode, OTHER);
        return new AgentProfile("Agent " + departmentName, preset.icon(), preset.description(), preset.actions(),
                List.of("CAPABILITY", "TENDER_DOCUMENT", "KNOWLEDGE"), preset.tools(), AgentCatalog.STEPS,
                "", null, true);
    }

    private AgentDefaults() {}
}
