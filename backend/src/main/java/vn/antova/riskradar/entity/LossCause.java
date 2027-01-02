package vn.antova.riskradar.entity;

/** Vì sao trượt. Mỗi nguyên nhân có cách xử lý riêng ở gói sau, xem docs/rut-kinh-nghiem-ca-truot. */
public enum LossCause {
    /** Chưa đủ năng lực: viết hay hơn không cứu được, phải biết trước khi quyết định dự thầu. */
    LACK_CAPACITY,
    /** Thiếu hoặc hết hạn giấy tờ. */
    MISSING_DOCUMENT,
    /** Có năng lực nhưng hồ sơ chưa chứng minh được. */
    NOT_PROVEN,
    /** Thua giá. Không thuộc yêu cầu nào và không gửi cho agent soạn. */
    PRICE,
    UNKNOWN
}
