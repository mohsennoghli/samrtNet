package ir.negahdar.salamat.modules.missing.repository;

import ir.negahdar.salamat.modules.missing.model.DisposalRecord;
import ir.negahdar.salamat.modules.missing.model.DisposalState;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisposalRecordRepository
        extends JpaRepository<DisposalRecord, Long> {

    List<DisposalRecord> findAllByOrderByRequestedAtDescIdDesc();

    List<DisposalRecord> findByEquipmentIdOrderByRequestedAtDescIdDesc(
            Long equipmentId);

    boolean existsByEquipmentIdAndState(Long equipmentId,
                                        DisposalState state);

    long countByState(DisposalState state);
}
