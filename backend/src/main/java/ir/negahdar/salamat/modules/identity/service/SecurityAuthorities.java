package ir.negahdar.salamat.modules.identity.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.negahdar.salamat.modules.identity.model.Role;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * تبدیل مجوزهای JSON نقش به GrantedAuthority برای Spring Security؛
 * نقشی که مجوز "*" دارد مدیر سیستم است (دسترسی ADMIN).
 */
public final class SecurityAuthorities {

    public static final String ADMIN = "ADMIN";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SecurityAuthorities() {
    }

    public static List<GrantedAuthority> of(Role role) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (role == null) {
            return authorities;
        }
        boolean admin = false;
        String permissions = role.getPermissions();
        if (permissions != null && !permissions.isBlank()) {
            try {
                for (JsonNode node : MAPPER.readTree(permissions)) {
                    String permission = node.asText();
                    if ("*".equals(permission)) {
                        admin = true;
                    } else {
                        authorities.add(new SimpleGrantedAuthority(permission));
                    }
                }
            } catch (Exception ignored) {
                // مجوز خراب = بدون دسترسی؛ خطا را به ورود کاربر سرایت نمی‌دهیم.
            }
        }
        if (admin) {
            authorities.add(new SimpleGrantedAuthority(ADMIN));
        }
        return authorities;
    }

    public static boolean isAdmin(Role role) {
        return of(role).stream().anyMatch(a -> ADMIN.equals(a.getAuthority()));
    }
}
