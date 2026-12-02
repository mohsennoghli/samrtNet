package ir.negahdar.salamat.repository;

import ir.negahdar.salamat.entity.ServiceContractEquipment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceContractEquipmentRepository extends JpaRepository<ServiceContractEquipment, ir.negahdar.salamat.entity.ServiceContractEquipmentId> {
}
