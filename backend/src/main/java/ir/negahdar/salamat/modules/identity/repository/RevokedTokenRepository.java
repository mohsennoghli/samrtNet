package ir.negahdar.salamat.modules.identity.repository;

import ir.negahdar.salamat.modules.identity.model.RevokedToken;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Long> {
    boolean existsByJti(String jti);

    @Modifying
    void deleteByExpiresAtBefore(LocalDateTime now);

    @Modifying
    void deleteByUserId(Long userId);
}
