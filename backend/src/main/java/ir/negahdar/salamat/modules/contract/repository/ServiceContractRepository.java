package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.ContractStatus;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceContractRepository
        extends JpaRepository<ServiceContract, Long> {

    boolean existsByContractNoIgnoreCase(String contractNo);

    boolean existsByContractNoIgnoreCaseAndIdNot(String contractNo, Long id);

    List<ServiceContract> findAllByOrderByEndDateAscIdAsc();

    List<ServiceContract> findByPreviousContractId(Long previousContractId);

    /** قراردادهای فعال با پایان تا تاریخ داده‌شده؛ برای هشدار انقضا (گام ۱۰). */
    List<ServiceContract> findByStatusAndEndDateLessThanEqualOrderByEndDateAsc(
            ContractStatus status, LocalDate endDate);
}
