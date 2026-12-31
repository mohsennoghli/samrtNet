package ir.negahdar.salamat.modules.reports.repository;

import ir.negahdar.salamat.modules.reports.model.AccreditationSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccreditationSettingsRepository
        extends JpaRepository<AccreditationSettings, Long> {
}
