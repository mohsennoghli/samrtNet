package ir.negahdar.salamat.modules.assistant.repository;

import ir.negahdar.salamat.modules.assistant.model.AssistantPendingAction;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantPendingActionRepository
        extends JpaRepository<AssistantPendingAction, Long> {
    Optional<AssistantPendingAction> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}
