package vn.antova.riskradar.dto;

import java.time.Instant;
import java.util.List;
import vn.antova.common.persistence.AiMode;

/** Tin báo chí về chủ đầu tư của một gói. Không lưu, không phải cảnh báo của lần quét: tin không có ca trượt và trang HSMT. */
public record InvestorNewsResponse(
        AiMode aiMode, String investor, String province, List<Item> items, int scanned, Instant since, Instant until) {

    /** mention là INVESTOR khi bài có tên chủ đầu tư, PROVINCE khi bài chỉ nhắc cùng tỉnh. label và quote có thể trống. */
    public record Item(
            String title, String url, Instant publishedAt, String mention, String label, String quote) {}
}
