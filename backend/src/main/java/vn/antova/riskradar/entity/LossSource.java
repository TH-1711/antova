package vn.antova.riskradar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Văn bản nói vì sao trượt, như thông báo kết quả lựa chọn nhà thầu. */
@Embeddable
public record LossSource(
        @Column(name = "source_document") String document,
        @Column(name = "source_page") Integer page,
        @Column(name = "source_quote") String quote) {}
