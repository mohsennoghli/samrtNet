package ir.negahdar.salamat.modules.equipment.repository;

import ir.negahdar.salamat.modules.equipment.model.EquipmentStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipmentStatusHistoryRepository extends JpaRepository<EquipmentStatusHistory, Long> {
}
