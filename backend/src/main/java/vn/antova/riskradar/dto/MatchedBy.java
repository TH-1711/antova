package vn.antova.riskradar.dto;

/** Vì sao một ca trượt được coi là liên quan tới gói đang xét, chắc nhất ở trên. */
public enum MatchedBy {
    /** Cùng chỉ số với một yêu cầu của gói. */
    METRIC,
    /** Cùng nhóm yêu cầu. */
    GROUP,
    /** Ca chưa gắn với yêu cầu nào, nên chỉ so được bằng chữ. Việc so do ai-service làm. */
    TEXT
}
