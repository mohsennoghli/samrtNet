package ir.negahdar.salamat.modules.notification.repository;

import ir.negahdar.salamat.modules.notification.model.EmailSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailSettingsRepository extends JpaRepository<EmailSettings, Long> {
}
