package ir.negahdar.salamat.repository;

import ir.negahdar.salamat.entity.WorkOrderPart;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderPartRepository extends JpaRepository<WorkOrderPart, Long> {
}
