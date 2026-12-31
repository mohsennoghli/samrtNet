package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.ServiceContractHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceContractHistoryRepository
        extends JpaRepository<ServiceContractHistory, Long> {

    List<ServiceContractHistory> findByContractIdOrderByChangedAtAscIdAsc(
            Long contractId);
}
