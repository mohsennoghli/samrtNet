package ir.negahdar.salamat.common.config;

import ir.negahdar.salamat.modules.identity.repository.UserRepository;
import ir.negahdar.salamat.modules.identity.service.JwtService;
import ir.negahdar.salamat.modules.identity.service.SecurityAuthorities;
import ir.negahdar.salamat.modules.identity.service.TokenRevocationService;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * امنیت با Spring Security و JWT (بدون نشست):
 * ورود با نام کاربری و رمز عبور، توکن ۸ ساعته، مدیریت کاربران فقط برای مدیر سیستم.
 * CSRF خاموش است چون API بدون نشست و با توکن Bearer کار می‌کند.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String UNAUTHORIZED_BODY =
            "{\"message\": \"توکن نامعتبر است یا منقضی شده است\"}";
    private static final String FORBIDDEN_BODY = "{\"message\": \"دسترسی ندارید\"}";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public JwtAuthFilter jwtAuthFilter(JwtService jwtService, UserRepository userRepository,
                                       TokenRevocationService tokenRevocationService) {
        return new JwtAuthFilter(jwtService, userRepository, tokenRevocationService);
    }

    /**
     * پیکربندی CORS داخل زنجیره Spring Security. لازم است چون پاسخ 401 فیلتر JWT
     * (توکن نامعتبر/منقضی) زنجیره را زود قطع می‌کند و به DispatcherServlet نمی‌رسد؛
     * بدون این تنظیم، آن پاسخ هدر CORS ندارد، مرورگر آن را پنهان می‌کند و فرانت‌اند
     * به‌جای 401 یک خطای شبکه (Failed to fetch) می‌بیند و به صفحه ورود برنمی‌گردد.
     * با این فیلتر، همه پاسخ‌ها — از جمله 401 — هدر CORS دارند.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // آدرس‌های محلی و شبکه داخلی بیمارستان/خانه تا گوشی با آی‌پی شبکه
        // محلی (مثل http://192.168.1.10:5173) هم بتواند API را صدا بزند.
        configuration.setAllowedOriginPatterns(List.of(
                "http://localhost:*", "https://localhost:*",
                "http://127.0.0.1:*", "https://127.0.0.1:*",
                "http://192.168.*:*", "https://192.168.*:*",
                "http://10.*:*", "https://10.*:*",
                "http://172.*:*", "https://172.*:*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtAuthFilter) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                // کنسول H2 (فقط پروفایل محلی h2) داخل فریم خودش کار می‌کند
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // بررسی سلامت اسکریپت نصب پایلوت؛ داده‌ای لو نمی‌دهد.
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        .requestMatchers("/api/users/**").hasAuthority(SecurityAuthorities.ADMIN)
                        // آماده‌سازی پایلوت: نقش‌ها، چک‌لیست و پشتیبان‌گیری فقط مدیر سیستم.
                        .requestMatchers("/api/pilot/**").hasAuthority(SecurityAuthorities.ADMIN)
                        .requestMatchers("/api/notifications/**").hasAuthority(SecurityAuthorities.ADMIN)
                        // تغییر آدرس عمومی برنامه (QR) فقط مدیر سیستم؛ خواندنش برای کاربران واردشده است.
                        .requestMatchers(HttpMethod.PUT, "/api/app-settings").hasAuthority(SecurityAuthorities.ADMIN)
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_BODY);
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            writeJson(response, HttpServletResponse.SC_FORBIDDEN, FORBIDDEN_BODY);
                        }))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void writeJson(HttpServletResponse response, int status, String body) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    }
}
