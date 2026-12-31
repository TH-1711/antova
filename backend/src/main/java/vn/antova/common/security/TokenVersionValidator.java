package vn.antova.common.security;

import java.util.UUID;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/** Từ chối token cấp trước lần đăng xuất gần nhất. Hỏi database ở mỗi request để có hiệu lực ngay. */
class TokenVersionValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error REVOKED = new OAuth2Error("invalid_token", "Token đã bị thu hồi.", null);

    private final TokenVersions tokenVersions;

    TokenVersionValidator(TokenVersions tokenVersions) {
        this.tokenVersions = tokenVersions;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        boolean current = jwt.getClaim(TokenIssuer.VERSION_CLAIM) instanceof Number version
                && tokenVersions.isTokenCurrent(UUID.fromString(jwt.getSubject()), version.intValue());
        return current ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(REVOKED);
    }
}
