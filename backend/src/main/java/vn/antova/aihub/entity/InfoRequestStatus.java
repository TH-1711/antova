package vn.antova.aihub.entity;

/** OPEN: agent đang chờ. ANSWERED: đã có người trả lời. CANCELLED: agent không còn chờ câu này nữa. */
public enum InfoRequestStatus {
    OPEN,
    ANSWERED,
    CANCELLED
}
