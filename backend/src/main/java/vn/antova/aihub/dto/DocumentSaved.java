package vn.antova.aihub.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** HSMT vừa được nạp. version là updatedAt của đúng bản này, để kết quả của bản cũ không đè bản mới. */
public record DocumentSaved(UUID companyId, UUID tenderId, Instant version, List<PageData> pages) {}
