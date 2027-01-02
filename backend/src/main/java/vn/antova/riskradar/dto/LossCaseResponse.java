package vn.antova.riskradar.dto;

import java.util.UUID;

/** shared là ca dùng chung, công ty không xóa được. Từ bidId trở đi trống với ca nhập tay không theo gói. */
public record LossCaseResponse(
        UUID id, String title, String category, String reason, String lesson, boolean shared,
        UUID bidId, String cause, boolean missedClarification, Requirement requirement, Source source) {

    /** Yêu cầu đã trượt. page và quote trống khi người dùng tự nhập. scoredAs là kết quả chấm trước khi nộp. */
    public record Requirement(
            String name, String condition, String group, Integer page, String quote, String scoredAs) {}

    public record Source(String document, Integer page, String quote) {}
}
