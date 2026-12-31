package vn.antova.common.security;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Phát JWT sống 12 giờ kể từ lúc đăng nhập hoặc đăng ký. Không có làm mới phiên. */
@Component
public class TokenIssuer {

    static final String COMPANY_CLAIM = "companyId";
    static final String VERSION_CLAIM = "tokenVersion";
    private static final Duration LIFETIME = Duration.ofHours(12);

    private final JwtEncoder encoder;
    private final Clock clock;

    public TokenIssuer(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    public String issue(UUID userId, UUID companyId, int tokenVersion) {
        var now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .subject(userId.toString())
                .claim(COMPANY_CLAIM, companyId.toString())
                .claim(VERSION_CLAIM, tokenVersion)
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
