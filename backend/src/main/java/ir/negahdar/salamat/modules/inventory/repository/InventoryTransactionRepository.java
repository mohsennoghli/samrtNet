package ir.negahdar.salamat.modules.inventory.repository;

import ir.negahdar.salamat.modules.inventory.model.InventoryTransaction;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryTransactionRepository
        extends JpaRepository<InventoryTransaction, Long> {

    List<InventoryTransaction> findTop100ByPartIdOrderByCreatedAtDescIdDesc(
            Long partId);

    List<InventoryTransaction> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAscIdAsc(
            LocalDateTime from, LocalDateTime toExclusive);
}
