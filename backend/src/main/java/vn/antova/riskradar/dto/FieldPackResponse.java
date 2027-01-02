package vn.antova.riskradar.dto;

import java.time.Instant;
import java.util.List;

/** Gói lĩnh vực ở một phiên bản. Chưa phát hành bản nào thì version 0, publishedAt trống. */
public record FieldPackResponse(String category, int version, Instant publishedAt, List<PackCheck> checks) {}
