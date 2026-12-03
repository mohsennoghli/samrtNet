package ir.negahdar.salamat.modules.identity.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * توکن JWT با امکانات داخلی جاوا و Jackson (بدون Spring Security و بدون وابستگی جدید):
 * HS256، هدر {"alg":"HS256","typ":"JWT"}، ادعاها: sub شناسه کاربر، mobile، role، iat و exp.
 * اعتبار توکن ۸ ساعت است.
 */
@Component
public class JwtService {

    private static final long TOKEN_TTL_SECONDS = 8 * 60 * 60;

    private final String secret;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JwtService(@Value("${app.jwt.secret}") String secret) {
        this.secret = secret;
    }

    /** ساخت توکن برای کاربر واردشده */
    public String createToken(Long userId, String mobile, String roleName) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", String.valueOf(userId));
        claims.put("mobile", mobile);
        claims.put("role", roleName);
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
        if (expNode.asLong() < Instant.now().getEpochSecond()) {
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
        String mobile = payload.hasNonNull("mobile") ? payload.get("mobile").asText() : null;
        String roleName = payload.hasNonNull("role") ? payload.get("role").asText() : null;
        return new Claims(userId, mobile, roleName);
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

    /** ادعاهای استخراج‌شده از یک توکن معتبر */
    public record Claims(Long userId, String mobile, String roleName) {
    }
}
