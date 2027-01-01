package vn.antova.aihub.entity;

/**
 * Bước hiện tại của một lần trích: chờ, đang đọc, đang lưu, xong, lỗi.
 * TODO(M2-30): phần trăm gán cố định theo bước, không đo tiến độ thật trong lúc AI đọc. Làm thật thì ai-service
 * phải báo số đoạn HSMT đã đọc xong.
 */
public enum ExtractionStep {
    QUEUED(0),
    READING(20),
    SAVING(90),
    DONE(100),
    FAILED(0);

    private final int percent;

    ExtractionStep(int percent) {
        this.percent = percent;
    }

    public int percent() {
        return percent;
    }
}
