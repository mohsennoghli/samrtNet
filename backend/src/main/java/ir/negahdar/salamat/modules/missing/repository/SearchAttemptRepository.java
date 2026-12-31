package ir.negahdar.salamat.modules.missing.repository;

import ir.negahdar.salamat.modules.missing.model.SearchAttempt;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SearchAttemptRepository
        extends JpaRepository<SearchAttempt, Long> {

    List<SearchAttempt> findByMissingCaseIdOrderByAttemptedAtAscIdAsc(
            Long missingCaseId);

    long countByMissingCaseId(Long missingCaseId);
}
