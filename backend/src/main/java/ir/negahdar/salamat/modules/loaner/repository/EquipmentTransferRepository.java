package ir.negahdar.salamat.modules.loaner.repository;

import ir.negahdar.salamat.modules.loaner.model.EquipmentTransfer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipmentTransferRepository
        extends JpaRepository<EquipmentTransfer, Long> {

    List<EquipmentTransfer> findAllByOrderByTransferredAtDescIdDesc();

    List<EquipmentTransfer> findByEquipmentIdOrderByTransferredAtDescIdDesc(
            Long equipmentId);
}
