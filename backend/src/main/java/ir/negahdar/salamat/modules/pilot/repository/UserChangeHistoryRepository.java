package ir.negahdar.salamat.modules.pilot.repository;

import ir.negahdar.salamat.modules.pilot.model.UserChangeHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserChangeHistoryRepository
        extends JpaRepository<UserChangeHistory, Long> {
    List<UserChangeHistory> findTop50ByOrderByCreatedAtDescIdDesc();
}
