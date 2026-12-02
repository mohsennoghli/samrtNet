package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrderChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderChecklistItemRepository extends JpaRepository<WorkOrderChecklistItem, Long> {
}
