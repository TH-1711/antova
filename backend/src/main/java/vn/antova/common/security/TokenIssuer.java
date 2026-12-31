package vn.antova.common.security;

import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Phát JWT. MVP: token không hết hạn. Token bị lộ dùng được cho tới khi đổi ANTOVA_JWT_SECRET,
 * nên thêm expiresAt trước khi có người dùng thật.
 */
@Component
public class TokenIssuer {

    static final String COMPANY_CLAIM = "companyId";
    /** Chưa có chức năng đổi vai trò. Khi có, token cũ vẫn mang vai trò cũ nên phải cho hết hạn hoặc tra lại. */
    static final String ROLE_CLAIM = "role";

    private final JwtEncoder encoder;

    public TokenIssuer(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public String issue(UUID userId, UUID companyId, String role) {
        var claims = JwtClaimsSet.builder()
                .subject(userId.toString())
                .claim(COMPANY_CLAIM, companyId.toString())
                .claim(ROLE_CLAIM, role)
                .issuedAt(Instant.now())
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
