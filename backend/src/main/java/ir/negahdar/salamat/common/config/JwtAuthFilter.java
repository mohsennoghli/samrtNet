package ir.negahdar.salamat.common.config;

import ir.negahdar.salamat.modules.identity.service.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * احراز هویت با JWT برای همه مسیرهای /api/** به‌جز ورود.
 * درخواست‌های بدون توکن یا با توکن نامعتبر/منقضی، 401 می‌گیرند.
 * درخواست‌های OPTIONS (پیش‌پرواز CORS) بدون توکن رد نمی‌شوند تا مرورگر بتواند
 * پیش‌بررسی CORS را انجام دهد؛ خودِ درخواست واقعی همچنان به توکن نیاز دارد.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String UNAUTHORIZED_BODY = "{\"message\": \"توکن نامعتبر است یا منقضی شده است\"}";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        boolean isLogin = "/api/auth/login".equals(uri) && "POST".equalsIgnoreCase(request.getMethod());
        boolean isApi = uri != null && uri.startsWith("/api/");
        boolean isPreflight = "OPTIONS".equalsIgnoreCase(request.getMethod());
        if (!isApi || isLogin || isPreflight) {
            filterChain.doFilter(request, response);
            return;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            unauthorized(response);
            return;
        }
        try {
            JwtService.Claims claims = jwtService.parse(header.substring("Bearer ".length()).trim());
            request.setAttribute("authUserId", claims.userId());
            request.setAttribute("authMobile", claims.mobile());
            request.setAttribute("authRole", claims.roleName());
        } catch (IllegalArgumentException e) {
            unauthorized(response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(UNAUTHORIZED_BODY.getBytes(StandardCharsets.UTF_8));
    }
}
