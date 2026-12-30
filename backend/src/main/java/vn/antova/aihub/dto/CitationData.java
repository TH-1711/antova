package vn.antova.aihub.dto;

/** Căn cứ: nhận từ AI để kiểm tra, và trả ra cho frontend. */
public record CitationData(int page, String quote) {

    public boolean hasSource() {
        return page > 0 && quote != null && !quote.isBlank();
    }
}
