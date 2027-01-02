package vn.antova.forecast.entity;

import java.util.Arrays;
import java.util.List;

/** Một lý do từ chối nói về điều gì. Khớp với Topic trong ai-service/app/reasons/schemas.py. */
public enum SignalTopic {
    CATEGORY(true),
    PROVINCE(true),
    INVESTOR(true),
    PRICE_LOW(true),
    PRICE_HIGH(true),
    /** Công ty thiếu năng lực: không phải sở thích. */
    CAPABILITY(false),
    /** Chỉ đúng lúc đó, như đang bận. */
    TEMPORARY(false),
    OTHER(false);

    private final boolean taste;

    SignalTopic(boolean taste) {
        this.taste = taste;
    }

    /** Chỉ sở thích mới đổi thứ hạng của gói khác. */
    public static List<SignalTopic> tastes() {
        return Arrays.stream(values()).filter(topic -> topic.taste).toList();
    }
}
