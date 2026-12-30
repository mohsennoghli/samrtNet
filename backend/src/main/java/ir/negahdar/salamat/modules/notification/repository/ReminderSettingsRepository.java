package ir.negahdar.salamat.modules.notification.repository;

import ir.negahdar.salamat.modules.notification.model.ReminderSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderSettingsRepository extends JpaRepository<ReminderSettings, Long> {
}
