package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.RecallEquipmentHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecallEquipmentHistoryRepository
        extends JpaRepository<RecallEquipmentHistory, Long> {
    List<RecallEquipmentHistory> findByRecallEquipmentIdOrderByChangedAtAscIdAsc(
            Long recallEquipmentId);

    void deleteByRecallEquipmentId(Long recallEquipmentId);
}
