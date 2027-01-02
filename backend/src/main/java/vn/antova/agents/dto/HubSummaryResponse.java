package vn.antova.agents.dto;

import java.util.Map;
import vn.antova.forecast.dto.BidResponse;

/** Một dòng của danh sách Hub. tasks đếm theo trạng thái, chỉ những task người gọi xem được. */
public record HubSummaryResponse(
        BidResponse bid, boolean created, int agents, Map<String, Long> tasks, long stuck) {}
