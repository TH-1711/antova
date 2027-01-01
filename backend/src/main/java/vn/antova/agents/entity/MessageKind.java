package vn.antova.agents.entity;

public enum MessageKind {
    COMMENT,
    /** Agent hỏi khi thiếu thông tin. */
    QUESTION,
    ANSWER,
    /** Ghi chú khi yêu cầu chỉnh sửa. */
    RETURN,
    SYSTEM
}
