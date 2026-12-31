package ir.negahdar.salamat.modules.missing.repository;

import ir.negahdar.salamat.modules.missing.model.MissingCaseHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MissingCaseHistoryRepository
        extends JpaRepository<MissingCaseHistory, Long> {

    List<MissingCaseHistory> findByMissingCaseIdOrderByCreatedAtAscIdAsc(
            Long missingCaseId);
}
