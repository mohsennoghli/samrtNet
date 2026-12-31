package ir.negahdar.salamat.modules.assistant.repository;

import ir.negahdar.salamat.modules.assistant.model.AssistantChangeHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantChangeHistoryRepository
        extends JpaRepository<AssistantChangeHistory, Long> {
    List<AssistantChangeHistory> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    List<AssistantChangeHistory> findTop50ByOrderByCreatedAtDescIdDesc();

    List<AssistantChangeHistory> findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(
            String entityType, Long entityId);
}
