package vn.antova.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

/** Đường dành cho máy: nhập gói thầu và chạy lịch nhắc hạn. Chưa đặt khóa thì đóng hẳn, token của người dùng cũng không vào được. */
@Configuration
class ImportSecurityConfig {

    private static final int MIN_KEY_BYTES = 32;
    private static final String UNAUTHORIZED =
            "{\"error\":{\"code\":\"unauthorized\",\"message\":\"Khóa nhập dữ liệu không đúng.\",\"details\":[]}}";

    @Bean
    @Order(1)
    SecurityFilterChain importSecurity(HttpSecurity http, @Value("${antova.import.key:}") String key)
            throws Exception {
        byte[] expected = key.getBytes(StandardCharsets.UTF_8);
        if (expected.length > 0 && expected.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("ANTOVA_IMPORT_KEY phải dài ít nhất 32 byte.");
        }
        return http
                .securityMatcher("/api/v1/tender-imports/**", "/api/v1/deadline-reminders/runs")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new KeyFilter(expected), AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    /** Không khai làm bean, vì Spring Boot sẽ gắn nó vào mọi đường dẫn. */
    private static final class KeyFilter extends OncePerRequestFilter {

        private final byte[] expected;

        private KeyFilter(byte[] expected) {
            this.expected = expected;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var given = request.getHeader("X-Import-Key");
            // isEqual so hết chuỗi, nên thời gian trả lời không lộ khóa đúng tới đâu.
            if (expected.length == 0 || given == null
                    || !MessageDigest.isEqual(expected, given.getBytes(StandardCharsets.UTF_8))) {
                response.setStatus(401);
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write(UNAUTHORIZED);
                return;
            }
            chain.doFilter(request, response);
        }
    }
}
