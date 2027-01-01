package vn.antova.common.persistence;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Phần giải thích AI kèm theo kết quả, lưu nguyên dạng chữ JSON. */
public final class Explanations {

    /** Bằng độ dài cột explanation. */
    private static final int MAX_LENGTH = 40_000;

    private static final Logger LOG = LoggerFactory.getLogger(Explanations.class);

    private Explanations() {}

    /**
     * Không phải object hoặc dài quá cột thì bỏ cả phần giải thích: cắt đôi sẽ hỏng JSON, còn kết quả
     * chính vẫn phải lưu được. ownerId là ID câu hỏi hoặc lần quét, để tra log. Không ghi nội dung.
     */
    public static String fit(String json, UUID ownerId) {
        if (json == null || json.startsWith("{") && json.length() <= MAX_LENGTH) {
            return json;
        }
        LOG.warn("Bỏ phần giải thích của {}, độ dài {}", ownerId, json.length());
        return null;
    }
}
