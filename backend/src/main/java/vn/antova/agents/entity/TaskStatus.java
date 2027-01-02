package vn.antova.agents.entity;

import java.util.Set;

public enum TaskStatus {
    /** Đề xuất, người giao chưa duyệt gửi. */
    PROPOSED,
    /** Chờ chạy. */
    QUEUED,
    /** Đang làm. */
    RUNNING,
    /** Chờ trả lời. */
    NEEDS_ANSWER,
    /** Chờ duyệt. */
    REVIEW,
    /** Đã đóng. */
    DONE,
    /** Đang kẹt: kết quả không phù hợp. */
    BLOCKED,
    /** Lỗi khi AI chạy. */
    FAILED,
    /** Hết hiệu lực. */
    OBSOLETE;

    /** Chỗ kẹt: cả app đếm theo hàm này. */
    public boolean stuck() {
        return this == FAILED || this == BLOCKED;
    }

    public boolean canBecome(TaskStatus next) {
        if (this != OBSOLETE && next == OBSOLETE) {
            return true;
        }
        return targets().contains(next);
    }

    private Set<TaskStatus> targets() {
        return switch (this) {
            case PROPOSED -> Set.of(QUEUED);
            case QUEUED -> Set.of(RUNNING, REVIEW);
            case RUNNING -> Set.of(NEEDS_ANSWER, REVIEW, FAILED);
            case NEEDS_ANSWER, FAILED -> Set.of(QUEUED, REVIEW);
            case BLOCKED -> Set.of(QUEUED, REVIEW);
            case REVIEW -> Set.of(DONE, QUEUED, BLOCKED, REVIEW);
            case DONE -> Set.of(QUEUED);
            case OBSOLETE -> Set.of();
        };
    }
}
