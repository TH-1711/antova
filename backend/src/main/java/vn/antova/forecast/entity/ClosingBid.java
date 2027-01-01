package vn.antova.forecast.entity;

import java.time.Instant;

/** Một gói dự thầu kèm hạn đóng của gói thầu. */
public record ClosingBid(Bid bid, Instant closingAt) {}
