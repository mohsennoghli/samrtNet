package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipment;
import ir.negahdar.salamat.modules.contract.model.ServiceContractEquipmentId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceContractEquipmentRepository
        extends JpaRepository<ServiceContractEquipment, ServiceContractEquipmentId> {

    List<ServiceContractEquipment> findByContractId(Long contractId);

    List<ServiceContractEquipment> findByEquipmentId(Long equipmentId);

    void deleteByContractId(Long contractId);
}
