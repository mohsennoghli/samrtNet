package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrderSyncOperation;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderSyncOperationRepository
        extends JpaRepository<WorkOrderSyncOperation, Long> {
    Optional<WorkOrderSyncOperation> findByClientOpId(String clientOpId);
}
