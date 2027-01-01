package vn.antova.agents.dto;

import java.util.UUID;

/** Task vừa được người giao duyệt gửi. recipientEmail trống khi phòng nhận chưa có người đại diện. */
public record TaskDispatched(UUID companyId, UUID taskId, String title, String recipientEmail) {}
