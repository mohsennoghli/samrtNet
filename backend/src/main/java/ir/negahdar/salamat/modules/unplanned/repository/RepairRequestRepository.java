package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.RepairRequest;
import ir.negahdar.salamat.modules.unplanned.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long> {
    long countByStatus(RequestStatus status);
}
