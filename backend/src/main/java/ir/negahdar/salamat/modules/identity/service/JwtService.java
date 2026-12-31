package ir.negahdar.salamat.modules.identity.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * توکن JWT با امکانات داخلی جاوا و Jackson (بدون وابستگی JWT):
 * HS256، هدر {"alg":"HS256","typ":"JWT"}، ادعاها: sub شناسه کاربر، username، role،
 * ver نسخه توکن (با تغییر رمز همه توکن‌ها باطل می‌شوند)، jti شناسه یکتای توکن، iat و exp.
 * اعتبار توکن ۸ ساعت است.
 */
@Component
public class JwtService {

    private static final Logger LOG = LoggerFactory.getLogger(JwtService.class);
    private static final long TOKEN_TTL_SECONDS = 8 * 60 * 60;
    private static final String DEV_DEFAULT_SECRET =
            "dev-only-change-me-in-production-0123456789abcdef";

    private final String secret;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JwtService(@Value("${app.jwt.secret}") String secret) {
        // JWT_SECRET خالی در .env نباید ورود را خراب کند؛ به راز
        // توسعه برمی‌گردیم و هشدار می‌دهیم (نصب پایلوت آن را پر می‌کند).
        this.secret = secret == null || secret.length() < 32
                ? DEV_DEFAULT_SECRET : secret;
    }

    /** هشدار در راه‌اندازی اگر راز پیش‌فرض توسعه استفاده شده باشد. */
    @PostConstruct
    public void warnIfDevSecret() {
        if (DEV_DEFAULT_SECRET.equals(secret)) {
            LOG.warn("JWT از راز پیش‌فرض توسعه استفاده می‌کند؛ در تولید JWT_SECRET را با یک راز تصادفی حداقل ۳۲ کاراکتری تنظیم کنید.");
        }
    }

    /** ساخت توکن برای کاربر واردشده */
    public String createToken(Long userId, String username, String roleName, int tokenVersion) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", String.valueOf(userId));
        claims.put("username", username);
        claims.put("role", roleName);
        claims.put("ver", tokenVersion);
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("iat", now);
        claims.put("exp", now + TOKEN_TTL_SECONDS);
        try {
            String headerPart = base64Url(objectMapper.writeValueAsBytes(header));
            String payloadPart = base64Url(objectMapper.writeValueAsBytes(claims));
            String signingInput = headerPart + "." + payloadPart;
            String signaturePart = base64Url(hmacSha256(signingInput));
            return signingInput + "." + signaturePart;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("ساخت توکن ناموفق بود", e);
        }
    }

    /** اعتبارسنجی توکن و برگرداندن ادعاها؛ در صورت امضای نادرست، قالب خراب یا انقضا خطا می‌دهد. */
    public Claims parse(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("توکن خالی است");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("قالب توکن نادرست است");
        }
        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSignature = hmacSha256(signingInput);
        byte[] actualSignature;
        try {
            actualSignature = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("امضای توکن نادرست است", e);
        }
        if (!MessageDigest.isEqual(expectedSignature, actualSignature)) {
            throw new IllegalArgumentException("امضای توکن نادرست است");
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
        } catch (Exception e) {
            throw new IllegalArgumentException("بدنه توکن نادرست است", e);
        }
        JsonNode expNode = payload.get("exp");
        if (expNode == null || !expNode.isNumber()) {
            throw new IllegalArgumentException("توکن فاقد تاریخ انقضاست");
        }
        long exp = expNode.asLong();
        if (exp < Instant.now().getEpochSecond()) {
            throw new IllegalArgumentException("توکن منقضی شده است");
        }
        JsonNode subNode = payload.get("sub");
        if (subNode == null || subNode.asText().isBlank()) {
            throw new IllegalArgumentException("توکن فاقد شناسه کاربر است");
        }
        Long userId;
        try {
            userId = Long.valueOf(subNode.asText());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("شناسه کاربر در توکن نادرست است", e);
        }
        String username = payload.hasNonNull("username") ? payload.get("username").asText() : null;
        String roleName = payload.hasNonNull("role") ? payload.get("role").asText() : null;
        String jti = payload.hasNonNull("jti") ? payload.get("jti").asText() : null;
        int tokenVersion = payload.hasNonNull("ver") ? payload.get("ver").asInt(0) : 0;
        return new Claims(userId, username, roleName, tokenVersion, jti, exp);
    }

    private byte[] hmacSha256(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("امضای HMAC-SHA256 در دسترس نیست", e);
        }
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** ادعاهای استخراج‌شده از یک توکن معتبر؛ expiresAt بر حسب ثانیه epoch است. */
    public record Claims(Long userId, String username, String roleName,
                         int tokenVersion, String jti, long expiresAt) {
    }
}
