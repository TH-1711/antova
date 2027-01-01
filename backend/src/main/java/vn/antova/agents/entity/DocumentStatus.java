package vn.antova.agents.entity;

public enum DocumentStatus {
    /** Mới tải lên, chưa dùng được. */
    DRAFT,
    /** Trưởng phòng đã duyệt. */
    APPROVED,
    /** Đã ngừng dùng, hoặc bị bản mới hơn thay. */
    RETIRED
}
