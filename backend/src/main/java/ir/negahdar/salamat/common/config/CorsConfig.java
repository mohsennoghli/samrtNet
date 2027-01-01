package ir.negahdar.salamat.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * فرانت‌اند اجازه فراخوانی API را دارد: روی همین کامپیوتر (localhost) و روی
 * گوشی/تبلت با آی‌پی شبکه محلی بیمارستان یا خانه (192.168/10/172).
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(
                        "http://localhost:*", "https://localhost:*",
                        "http://127.0.0.1:*", "https://127.0.0.1:*",
                        "http://192.168.*:*", "https://192.168.*:*",
                        "http://10.*:*", "https://10.*:*",
                        "http://172.*:*", "https://172.*:*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
