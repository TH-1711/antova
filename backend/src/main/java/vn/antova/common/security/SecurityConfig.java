package vn.antova.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {

    private static final String UNAUTHORIZED =
            "{\"error\":{\"code\":\"unauthorized\",\"message\":\"Bạn cần đăng nhập.\",\"details\":[]}}";
    private static final String FORBIDDEN = "{\"error\":{\"code\":\"forbidden\","
            + "\"message\":\"Chỉ quản trị viên của công ty làm được việc này.\",\"details\":[]}}";

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, e) -> write(response, 401, UNAUTHORIZED);
        AccessDeniedHandler forbidden = (request, response, e) -> write(response, 403, FORBIDDEN);
        return http
                // Token nằm trong header Authorization, trình duyệt không tự gửi, nên không cần CSRF token.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        // Kho năng lực, cả đọc lẫn ghi: chỉ màn "Năng lực công ty" dùng.
                        .requestMatchers("/api/v1/capabilities/**").hasRole("ADMIN")
                        // Xếp người vào phòng, và thêm sửa phòng ban. Đọc danh sách phòng thì ai cũng được.
                        .requestMatchers("/api/v1/members/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/departments").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/departments/*").hasRole("ADMIN")
                        // Tạo Hub và cho phòng ra khỏi đội. Sửa agent thì người đại diện cũng được, service kiểm.
                        .requestMatchers(HttpMethod.POST, "/api/v1/hubs").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/hubs/*/agents/*").hasRole("ADMIN")
                        // Duyệt, khóa và mở khóa hồ sơ. Đọc và tải về thì ADMIN và STAFF đều được.
                        .requestMatchers(HttpMethod.POST, "/api/v1/approvals", "/api/v1/bids/*/locks").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/drafts/*", "/api/v1/bids/*/locks/*").hasRole("ADMIN")
                        // Duyệt và bỏ duyệt mẫu kiểm. Soạn và sửa mẫu thì vai nào cũng được.
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/templates/*").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
                .build();
    }

    /** Token phát trước khi có vai trò thì không có claim, nên không được quyền nào tới khi đăng nhập lại. */
    private static JwtAuthenticationConverter roleConverter() {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(TokenIssuer.ROLE_CLAIM);
        roles.setAuthorityPrefix("ROLE_");
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    private static void write(HttpServletResponse response, int status, String body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(body);
    }
    @Bean
    SecretKey jwtKey(@Value("${antova.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("ANTOVA_JWT_SECRET phải dài ít nhất 32 byte.");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey) {
        return NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return NimbusJwtEncoder.withSecretKey(jwtKey).build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
