package vn.antova.aihub.dto;

import java.math.BigDecimal;

/** Chỉ số AI gợi ý bổ sung vào kho năng lực, từ con số người dùng vừa nêu. */
public record ScoreTurnProposal(String field, BigDecimal value, String unit) {}
