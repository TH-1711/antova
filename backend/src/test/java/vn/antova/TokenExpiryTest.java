package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.security.TokenIssuer;

/** Hạn 12 giờ của token đăng nhập. Token cũ được cấp bằng đồng hồ giả lùi về quá khứ. */
class TokenExpiryTest extends ApiTestSupport {

    @Autowired
    JwtEncoder encoder;

    @Autowired
    JwtDecoder decoder;

    @Test
    void tokenChuaDu12GioThiDungDuoc() throws Exception {
        callWith(issuedAgo(Duration.ofHours(12).minusMinutes(1))).andExpect(status().isOk());
    }

    @Test
    void tokenQua12GioThiBiTuChoi() throws Exception {
        expectUnauthorized(issuedAgo(Duration.ofHours(12).plusSeconds(5)));
    }

    @Test
    void tokenKhongGhiHanThiBiTuChoi() throws Exception {
        var user = registeredToken();
        var claims = JwtClaimsSet.builder()
                .subject(user.getSubject())
                .claim("companyId", user.getClaimAsString("companyId"))
                .claim("tokenVersion", 0)
                .issuedAt(Instant.now())
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        expectUnauthorized(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue());
    }

    @Test
    void dangKyVaDangNhapDeuCapToken12Gio() throws Exception {
        var email = newEmail();
        expectLives12Hours(register(email).substring("Bearer ".length()));

        var body = mvc.perform(json("/api/v1/auth/login", """
                        {"email":"%s","password":"matkhau123"}
                        """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        expectLives12Hours(JsonPath.read(body, "$.data.token"));
    }

    /** Tài khoản phải có thật, nếu không token bị từ chối vì lý do khác chứ không phải vì hạn. */
    private Jwt registeredToken() throws Exception {
        return decoder.decode(register(newEmail()).substring("Bearer ".length()));
    }

    private String issuedAgo(Duration age) throws Exception {
        var user = registeredToken();
        var clock = Clock.fixed(Instant.now().minus(age), ZoneOffset.UTC);
        return new TokenIssuer(encoder, clock).issue(
                UUID.fromString(user.getSubject()), UUID.fromString(user.getClaimAsString("companyId")), 0);
    }

    private ResultActions callWith(String token) throws Exception {
        return mvc.perform(get("/api/v1/tenders").header("Authorization", "Bearer " + token));
    }

    private void expectUnauthorized(String token) throws Exception {
        callWith(token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"))
                .andExpect(jsonPath("$.error.message").isNotEmpty());
    }

    private void expectLives12Hours(String token) {
        var jwt = decoder.decode(token);
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plus(Duration.ofHours(12)));
    }
}
