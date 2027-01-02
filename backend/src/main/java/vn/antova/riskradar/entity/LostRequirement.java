package vn.antova.riskradar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Yêu cầu đã trượt, chép lại lúc ghi ca. metric, page và quote trống khi người dùng tự nhập yêu cầu mà bước trích bỏ
 * sót. scoredAs là kết quả chấm trước khi nộp: trượt mà từng được chấm đạt thì bộ chấm hoặc hồ sơ có chỗ sai.
 */
@Embeddable
public record LostRequirement(
        @Column(name = "requirement_name") String name,
        @Column(name = "requirement_condition") String condition,
        @Column(name = "requirement_group") String group,
        @Column(name = "requirement_metric") String metric,
        @Column(name = "requirement_page") Integer page,
        @Column(name = "requirement_quote") String quote,
        @Column(name = "scored_as") String scoredAs) {}
