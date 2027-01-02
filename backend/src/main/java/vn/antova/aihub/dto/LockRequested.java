package vn.antova.aihub.dto;

import java.util.UUID;
import vn.antova.common.security.CurrentUser;

/** Sắp khóa hồ sơ. Module nào thấy chưa khóa được thì ném lỗi, cả lệnh khóa hủy theo. */
public record LockRequested(CurrentUser user, UUID bidId) {}
