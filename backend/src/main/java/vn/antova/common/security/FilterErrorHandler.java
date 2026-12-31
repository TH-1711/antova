package vn.antova.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Kiểm token chạy trước controller nên lỗi ở đó, như mất kết nối database, không tự tới ApiExceptionHandler.
 * Filter này chuyển lỗi sang đó để response vẫn đúng vỏ error. Token sai vẫn do Spring Security trả 401.
 */
class FilterErrorHandler extends OncePerRequestFilter {

    private final HandlerExceptionResolver resolver;

    FilterErrorHandler(HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } catch (RuntimeException e) {
            if (response.isCommitted() || resolver.resolveException(request, response, null, e) == null) {
                throw e;
            }
        }
    }
}
