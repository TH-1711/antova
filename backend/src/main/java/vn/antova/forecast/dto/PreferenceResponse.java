package vn.antova.forecast.dto;

import java.util.List;

/** Điểm cộng hoặc trừ cho một gói theo các lựa chọn trước của công ty, kèm lời giải thích. */
public record PreferenceResponse(int points, List<String> reasons) {}
