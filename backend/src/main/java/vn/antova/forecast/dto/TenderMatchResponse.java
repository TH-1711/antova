package vn.antova.forecast.dto;

import java.util.List;

/** reasons rỗng nghĩa là gói hợp khẩu vị. preference chỉ đổi thứ hạng, không làm gói bị loại. */
public record TenderMatchResponse(List<RejectReason> reasons, PreferenceResponse preference) {}
