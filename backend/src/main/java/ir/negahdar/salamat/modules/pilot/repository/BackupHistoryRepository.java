package ir.negahdar.salamat.modules.pilot.repository;

import ir.negahdar.salamat.modules.pilot.model.BackupHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BackupHistoryRepository
        extends JpaRepository<BackupHistory, Long> {
    List<BackupHistory> findTop50ByOrderByCreatedAtDescIdDesc();
}
