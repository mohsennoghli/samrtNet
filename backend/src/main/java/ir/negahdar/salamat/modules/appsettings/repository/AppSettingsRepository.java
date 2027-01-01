package ir.negahdar.salamat.modules.appsettings.repository;

import ir.negahdar.salamat.modules.appsettings.model.AppSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSettingsRepository extends JpaRepository<AppSettings, Long> {
}
