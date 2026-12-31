package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.RepairRequest;
import ir.negahdar.salamat.modules.unplanned.model.RequestStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long> {
    long countByStatus(RequestStatus status);

    /** همه درخواست‌ها با دستگاه/درخواست‌کننده برای جست‌وجوی سراسری. */
    @Query("SELECT r FROM RepairRequest r "
            + "LEFT JOIN FETCH r.equipment "
            + "LEFT JOIN FETCH r.requester")
    List<RepairRequest> findAllForSearch();
}
