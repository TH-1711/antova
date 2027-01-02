package vn.antova.forecast.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Một ý kiến của công ty về một gói cũ. topic trống là đã tham gia, tức là thích cả lĩnh vực, địa bàn, chủ đầu tư. */
public record PreferenceVote(
        String topic, UUID tenderId, String category, String province, String investor, BigDecimal price) {}
