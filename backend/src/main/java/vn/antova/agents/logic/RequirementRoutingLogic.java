package vn.antova.agents.logic;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.RequirementResponse;

/**
 * AI Manager chia yêu cầu HSMT về phòng ban theo từ khóa.
 * TODO(M2-AI): chia bằng từ khóa là giả lập, chưa nhờ mô hình đọc nghĩa của yêu cầu.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class RequirementRoutingLogic {

    private static final String FALLBACK = "TECHNICAL";

    /** Thứ tự là thứ tự ưu tiên: từ khóa hẹp đứng trước từ khóa rộng. */
    private static final Map<String, List<String>> KEYWORDS = keywords();

    /** Yêu cầu theo mã phòng. Không khớp từ khóa nào thì giao Kỹ thuật. */
    public Map<String, List<RequirementResponse>> route(List<RequirementResponse> requirements) {
        return requirements.stream()
                .collect(Collectors.groupingBy(this::departmentOf, LinkedHashMap::new, Collectors.toList()));
    }

    String departmentOf(RequirementResponse requirement) {
        var text = plain(requirement.name() + " " + requirement.condition());
        return KEYWORDS.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(text::contains))
                .map(Map.Entry::getKey)
                .findFirst().orElse(FALLBACK);
    }

    private static String plain(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    private static Map<String, List<String>> keywords() {
        var map = new LinkedHashMap<String, List<String>>();
        map.put("HR", List.of("nhân sự", "chứng chỉ hành nghề", "bằng cấp", "kỹ sư", "cán bộ chủ chốt"));
        map.put("SALES", List.of("hợp đồng tương tự", "kinh nghiệm", "đơn dự thầu"));
        map.put("FINANCE", List.of("tài chính", "doanh thu", "bảo đảm dự thầu", "bảo lãnh", "thuế", "vốn", "tín dụng"));
        map.put("PURCHASING", List.of("xuất xứ", "nhà sản xuất", "giấy phép bán hàng", "đại lý", "hàng hóa"));
        map.put("WAREHOUSE", List.of("thiết bị thi công", "máy móc", "phương tiện", "kho bãi"));
        map.put("PROJECT", List.of("tiến độ", "kế hoạch triển khai", "tổ chức thực hiện"));
        map.put("LEGAL", List.of("đăng ký doanh nghiệp", "pháp lý", "tư cách", "ủy quyền", "liên danh"));
        map.put("TECHNICAL", List.of("kỹ thuật", "giải pháp", "thông số", "cấu hình", "bảo hành"));
        return map;
    }
}
