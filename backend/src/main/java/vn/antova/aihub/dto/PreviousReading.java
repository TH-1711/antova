package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;
import vn.antova.common.persistence.AiMode;

/** Lần trích trước, để chỉ đọc lại phần HSMT đã đổi. requirementIds và quotes cùng thứ tự. */
public record PreviousReading(List<PageData> pages, List<UUID> requirementIds, List<String> quotes, AiMode mode) {}
