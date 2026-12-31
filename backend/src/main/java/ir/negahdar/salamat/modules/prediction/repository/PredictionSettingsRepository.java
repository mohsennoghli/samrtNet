package ir.negahdar.salamat.modules.prediction.repository;

import ir.negahdar.salamat.modules.prediction.model.PredictionSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionSettingsRepository
        extends JpaRepository<PredictionSettings, Long> {
}
