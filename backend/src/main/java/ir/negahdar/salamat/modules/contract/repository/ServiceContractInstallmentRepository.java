package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.ServiceContractInstallment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceContractInstallmentRepository
        extends JpaRepository<ServiceContractInstallment, Long> {

    List<ServiceContractInstallment> findByContractIdOrderByInstallmentNoAsc(
            Long contractId);

    void deleteByContractId(Long contractId);
}
