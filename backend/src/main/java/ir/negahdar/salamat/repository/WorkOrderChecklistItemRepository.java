package ir.negahdar.salamat.repository;

import ir.negahdar.salamat.entity.WorkOrderChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderChecklistItemRepository extends JpaRepository<WorkOrderChecklistItem, Long> {
}
