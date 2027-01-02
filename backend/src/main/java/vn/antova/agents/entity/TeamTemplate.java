package vn.antova.agents.entity;

import java.util.List;

/** Mẫu đội: những phòng có sẵn nên tham gia. Bid Manager thêm bớt phòng sau khi chọn mẫu. */
public enum TeamTemplate {
    FULL("ICT/SI đầy đủ",
            List.of("LEGAL", "FINANCE", "SALES", "PURCHASING", "HR", "WAREHOUSE", "TECHNICAL", "PROJECT")),
    GOODS("Mua sắm hàng hóa",
            List.of("LEGAL", "FINANCE", "SALES", "PURCHASING", "WAREHOUSE", "TECHNICAL", "PROJECT")),
    SERVICE("Dịch vụ kỹ thuật",
            List.of("LEGAL", "SALES", "PURCHASING", "HR", "WAREHOUSE", "TECHNICAL", "PROJECT"));

    private final String label;
    private final List<String> departmentCodes;

    TeamTemplate(String label, List<String> departmentCodes) {
        this.label = label;
        this.departmentCodes = departmentCodes;
    }

    public String label() {
        return label;
    }

    public List<String> departmentCodes() {
        return departmentCodes;
    }
}
