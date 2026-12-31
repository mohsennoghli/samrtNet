package ir.negahdar.salamat.common.config;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.identity.service.JwtService;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.identity.service.TokenRevocationService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * احراز هویت با JWT در زنجیره Spring Security (نه فیلتر سرولت جدا؛ در SecurityConfig ثبت می‌شود).
 * برای همه مسیرهای /api/** به‌جز ورود: توکن باید معتبر باشد، باطل نشده باشد،
 * نسخه‌اش با نسخه کاربر بخواند و کاربر فعال باشد. در صورت تایید، Authentication
 * با مجوزهای نقش در SecurityContext گذاشته می‌شود.
 * درخواست‌های OPTIONS (پیش‌پرواز CORS) بدون توکن رد نمی‌شوند.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String UNAUTHORIZED_BODY = "{\"message\": \"توکن نامعتبر است یا منقضی شده است\"}";
    private static final String MUST_CHANGE_BODY =
            "{\"message\": \"رمز موقت است؛ اول رمز عبور را تغییر دهید\", \"mustChangePassword\": true}";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final TokenRevocationService tokenRevocationService;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository,
                         TokenRevocationService tokenRevocationService) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.tokenRevocationService = tokenRevocationService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        boolean isLogin = "/api/auth/login".equals(uri) && "POST".equalsIgnoreCase(request.getMethod());
        // بررسی سلامت اسکریپت نصب پایلوت بدون ورود است و داده‌ای لو نمی‌دهد.
        boolean isHealth = "/api/health".equals(uri) && "GET".equalsIgnoreCase(request.getMethod());
        boolean isApi = uri != null && uri.startsWith("/api/");
        boolean isPreflight = "OPTIONS".equalsIgnoreCase(request.getMethod());
        if (!isApi || isLogin || isHealth || isPreflight) {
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
            if (tokenRevocationService.isRevoked(claims.jti())) {
                unauthorized(response);
                return;
            }
            User user = userRepository.findById(claims.userId()).orElse(null);
            if (user == null || !user.isActive() || user.getTokenVersion() != claims.tokenVersion()) {
                unauthorized(response);
                return;
            }
            // اجبار تغییر رمز در اولین ورود (گام ۱۸): با رمز موقت فقط
            // تغییر رمز و خروج ممکن است، نه استفاده از برنامه.
            if (user.isMustChangePassword()
                    && !"/api/auth/change-password".equals(uri)
                    && !"/api/auth/logout".equals(uri)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(MUST_CHANGE_BODY);
                return;
            }
            AppUserDetails principal = new AppUserDetails(
                    user.getId(), user.getUsername(), user.getPasswordHash(), true,
                    SecurityAuthorities.of(user.getRole()));
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    principal, null, principal.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            request.setAttribute("authUserId", user.getId());
            request.setAttribute("authJti", claims.jti());
            request.setAttribute("authExpiresAt", claims.expiresAt());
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
