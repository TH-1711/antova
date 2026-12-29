package vn.antova.common.security;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Người đang gọi API. companyId luôn lấy từ token, không bao giờ lấy từ request. */
public record CurrentUser(UUID userId, UUID companyId) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                UUID.fromString(jwt.getClaimAsString(TokenIssuer.COMPANY_CLAIM)));
    }
}
