package vn.antova.forecast.entity;

import java.util.List;

/** Đã lưu, đang soạn, đã nộp, trúng, trượt. */
public enum BidStatus {
    SAVED,
    PREPARING,
    SUBMITTED,
    WON,
    LOST;

    /** Các bước được chuyển tới. Luôn có đường lùi một bước để sửa khi bấm nhầm. */
    public List<BidStatus> next() {
        return switch (this) {
            case SAVED -> List.of(PREPARING);
            case PREPARING -> List.of(SUBMITTED, SAVED);
            case SUBMITTED -> List.of(WON, LOST, PREPARING);
            case WON, LOST -> List.of(SUBMITTED);
        };
    }
}
