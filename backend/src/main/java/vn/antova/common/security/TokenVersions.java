package vn.antova.common.security;

import java.util.UUID;

/** Nơi giữ số phiên bản token của từng tài khoản. Module account cài đặt, vì common không biết module nào. */
public interface TokenVersions {

    /** Sai khi tài khoản đã đăng xuất sau lúc cấp token, hoặc không còn tồn tại. */
    boolean isTokenCurrent(UUID userId, int tokenVersion);
}
