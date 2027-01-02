package vn.antova.aihub.entity;

import java.util.List;

/**
 * Khung hồ sơ thường gặp, lấy từ tài liệu tổng hợp và HSMT mẫu.
 * Chưa đối chiếu với văn bản luật, cần người làm thầu xem lại. Mục liên danh Bid Manager tự thêm.
 */
public enum DossierFrame {
    COVER_LETTER(1, "Đơn dự thầu và cam kết", DossierItemKind.TEXT, DraftKind.COVER_LETTER, null, true),
    BID_SECURITY(2, "Bảo đảm dự thầu", DossierItemKind.FILE, null, "FINANCE", true),
    LEGAL(3, "Hồ sơ pháp lý, chứng nhận", DossierItemKind.MIXED, DraftKind.CAPABILITY, "LEGAL", true),
    FINANCE(4, "Năng lực tài chính", DossierItemKind.MIXED, DraftKind.CAPABILITY, "FINANCE", true),
    CONTRACTS(5, "Hợp đồng tương tự", DossierItemKind.MIXED, DraftKind.CAPABILITY, "SALES", true),
    PERSONNEL(6, "Nhân sự chủ chốt", DossierItemKind.MIXED, DraftKind.PERSONNEL, "HR", false),
    EQUIPMENT(7, "Thiết bị", DossierItemKind.MIXED, DraftKind.CAPABILITY, "WAREHOUSE", false),
    VENDOR(8, "Tài liệu của hãng", DossierItemKind.MIXED, DraftKind.TECHNICAL, "PURCHASING", false),
    TECHNICAL(9, "Đề xuất kỹ thuật, bảng đáp ứng", DossierItemKind.TEXT, DraftKind.TECHNICAL, "TECHNICAL", true),
    SCHEDULE(10, "Tiến độ thực hiện", DossierItemKind.TEXT, DraftKind.TECHNICAL, "PROJECT", true),
    PRICE(11, "Bảng giá", DossierItemKind.PRICE, null, null, true);

    public static final List<DossierFrame> ALL = List.of(values());

    private final int position;
    private final String title;
    private final DossierItemKind kind;
    private final DraftKind draftKind;
    private final String departmentCode;
    private final boolean always;

    DossierFrame(int position, String title, DossierItemKind kind, DraftKind draftKind, String departmentCode,
            boolean always) {
        this.position = position;
        this.title = title;
        this.kind = kind;
        this.draftKind = draftKind;
        this.departmentCode = departmentCode;
        this.always = always;
    }

    public int position() {
        return position;
    }

    public String title() {
        return title;
    }

    public DossierItemKind kind() {
        return kind;
    }

    public DraftKind draftKind() {
        return draftKind;
    }

    public String departmentCode() {
        return departmentCode;
    }

    public boolean always() {
        return always;
    }
}
