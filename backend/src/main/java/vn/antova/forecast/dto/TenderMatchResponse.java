package vn.antova.forecast.dto;

import java.util.List;

/** reasons rỗng nghĩa là gói hợp khẩu vị. */
public record TenderMatchResponse(List<RejectReason> reasons) {}
