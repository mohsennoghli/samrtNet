package ir.negahdar.salamat.modules.pilot.repository;

import ir.negahdar.salamat.modules.pilot.model.PilotChecklistState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PilotChecklistStateRepository
        extends JpaRepository<PilotChecklistState, String> {
}
