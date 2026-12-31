package ir.negahdar.salamat.modules.assistant.repository;

import ir.negahdar.salamat.modules.assistant.model.AssistantConversationContext;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantConversationContextRepository
        extends JpaRepository<AssistantConversationContext, Long> {
}
