package ir.negahdar.salamat.modules.identity.service;

import ir.negahdar.salamat.modules.identity.model.RevokedToken;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.identity.repository.RevokedTokenRepository;
import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ابطال توکن JWT با خروج؛ بررسی ابطال و پاک‌سازی دوره‌ای توکن‌های منقضی‌شده. */
@Service
public class TokenRevocationService {

    private final RevokedTokenRepository revokedTokenRepository;

    public TokenRevocationService(RevokedTokenRepository revokedTokenRepository) {
        this.revokedTokenRepository = revokedTokenRepository;
    }

    @Transactional
    public void revoke(String jti, User user, LocalDateTime expiresAt) {
        if (jti == null || jti.isBlank() || revokedTokenRepository.existsByJti(jti)) {
            return;
        }
        RevokedToken token = new RevokedToken();
        token.setJti(jti);
        token.setUser(user);
        token.setExpiresAt(expiresAt);
        revokedTokenRepository.save(token);
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String jti) {
        return jti != null && revokedTokenRepository.existsByJti(jti);
    }

    /** پاک‌سازی روزانه توکن‌های باطل‌شده‌ای که دیگر منقضی شده‌اند (ساعت ۳ بامداد). */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpired() {
        revokedTokenRepository.deleteByExpiresAtBefore(LocalDateTime.now());
    }
}
